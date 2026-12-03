package com.example.features.intelligence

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.util.Formatters
import com.example.database.entity.AlertRecordEntity
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.ConsumptionDiagnosticReport
import com.example.domain.model.DiagnosticCycleSnapshot
import com.example.domain.model.DiagnosticFinding
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.domain.model.DiagnosticSeverity
import com.example.domain.model.DiagnosticTrendType
import com.example.features.charts.FilterChipButton
import com.example.features.charts.SummaryBadgeCard
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassDivider
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal fun resolveDiagnosticVisualColor(
    severity: DiagnosticSeverity,
    isPositive: Boolean,
    dynamicPrimary: Color = Color(0xFF1AA7FF)
): Color = when {
    severity == DiagnosticSeverity.ALERT -> Color(0xFFFF5252)
    severity == DiagnosticSeverity.ATTENTION -> Color(0xFFFFB800)
    severity == DiagnosticSeverity.NORMAL && isPositive -> StatusGreen
    severity == DiagnosticSeverity.NORMAL -> dynamicPrimary
    else -> Color(0xFF94A3B8)
}

internal fun resolveDiagnosticVisualLabel(
    severity: DiagnosticSeverity,
    isPositive: Boolean
): String = when {
    severity == DiagnosticSeverity.ALERT -> "Alerta de consumo"
    severity == DiagnosticSeverity.ATTENTION -> "Atenção"
    severity == DiagnosticSeverity.NORMAL && isPositive -> "Tendência positiva"
    severity == DiagnosticSeverity.NORMAL -> "Estabilidade"
    else -> "Dados insuficientes"
}

internal fun LazyListScope.diagnosticTabItems(
    uiState: VehicleIntelligenceUiState,
    onSelectDiagnosticFuel: (String) -> Unit,
    onSelectDiagnosticPeriod: (DiagnosticPeriodFilter) -> Unit,
    onSelectFindingDetail: (DiagnosticFinding) -> Unit,
    onNavigateToAlerts: () -> Unit
) {
    val diag = uiState.diagnostic
    val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + diag.availableFuels
    val sevBadgeLabel = resolveDiagnosticVisualLabel(diag.severity, diag.isPositiveTrend)

    item(key = "diag_header_card") {
        val fuelTheme = LocalFuelVisualTheme.current
        val sevColor = resolveDiagnosticVisualColor(diag.severity, diag.isPositiveTrend, fuelTheme.primary)
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = diag.severity == DiagnosticSeverity.ALERT || diag.severity == DiagnosticSeverity.ATTENTION,
            testTag = "diag_summary_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "COMBUSTÍVEL (ANÁLISE ISOLADA)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(fuelChoices) { fuel ->
                        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                        val isSelected = if (isAll) {
                            ChartsAdvancedAnalytics.isAllFilter(diag.selectedFuelFilter)
                        } else {
                            ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(diag.selectedFuelFilter)
                        }
                        FilterChipButton(
                            label = if (isAll) "Todos" else fuel,
                            isSelected = isSelected,
                            accentColor = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent,
                            testTag = "diag_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onSelectDiagnosticFuel(fuel) }
                        )
                    }
                }

                Text(
                    text = "PERÍODO CONSIDERADO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DiagnosticPeriodFilter.entries) { period ->
                        FilterChipButton(
                            label = period.label,
                            isSelected = uiState.diagnosticPeriodFilter == period,
                            accentColor = fuelTheme.primary,
                            testTag = "diag_period_chip_${period.name.lowercase()}",
                            onClick = { onSelectDiagnosticPeriod(period) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0x45FFFFFF))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = diag.summaryTitle.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = diag.periodLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        )
                    }
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = sevColor.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, sevColor.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = sevBadgeLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 9.sp
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${diag.analyzedCyclesCount} ciclo(s) fechado(s)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }

                Text(
                    text = diag.summaryDescription,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = TextSecondary)
                )

                // Badge de tendência cronológica identificada
                DiagnosticTrendBanner(
                    trendType = diag.trendType,
                    trendSummary = diag.trendSummary
                )

                if (diag.severity != DiagnosticSeverity.INSUFFICIENT_DATA && diag.historicalAvgKmPerLiter != null) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryBadgeCard(
                            label = "MÉDIA HIST.",
                            value = "${Formatters.formatNumber(diag.historicalAvgKmPerLiter, 2)} km/L",
                            accent = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadgeCard(
                            label = "RECENTE",
                            value = diag.recentAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                            accent = fuelTheme.highlight,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadgeCard(
                            label = "VARIAÇÃO",
                            value = diag.deltaPercent?.let { Formatters.formatSignedPercent(it) } ?: "--",
                            accent = sevColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SummaryBadgeCard(
                            label = "CUSTO HIST.",
                            value = diag.historicalAvgCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                            accent = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadgeCard(
                            label = "CUSTO REC.",
                            value = diag.recentAvgCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                            accent = fuelTheme.highlight,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBadgeCard(
                            label = "OSCILAÇÃO (CV)",
                            value = diag.variationCoefficientPercent?.let { "${Formatters.formatNumber(it, 1)}%" } ?: "--",
                            accent = Color(0xFFFFB800),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                diag.comparativeSummary?.let { compText ->
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = fuelTheme.primary,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = compText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                            )
                        }
                    }
                }

                if (diag.excludedMixedCyclesCount > 0 || diag.openPartialEntriesCount > 0) {
                    Text(
                        text = "Confiabilidade: ${diag.excludedMixedCyclesCount} ciclo(s) misto(s) excluído(s) da base individual • ${diag.openPartialEntriesCount} registro(s) em aberto ignorado(s).",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                    )
                }
            }
        }
    }

    // Impacto financeiro estimado do consumo em R$ (ciclos fechados puros por combustível)
    if (uiState.diagnosticFinancialImpacts.isNotEmpty()) {
        item(key = "diag_financial_impact_section") {
            ConsumptionFinancialImpactPanel(
                impacts = uiState.diagnosticFinancialImpacts,
                testTag = "diag_financial_impact_panel"
            )
        }
    }

    // Quando "Todos" possui 2+ combustíveis, exibe painéis isolados por combustível
    if (ChartsAdvancedAnalytics.isAllFilter(diag.selectedFuelFilter) && diag.perFuelReports.size > 1) {
        item(key = "diag_per_fuel_header") {
            Text(
                text = "AVALIAÇÃO ISOLADA POR COMBUSTÍVEL",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(diag.perFuelReports, key = { "per_fuel_${it.selectedFuelFilter}" }) { fuelRep ->
            PerFuelDiagnosticCard(
                report = fuelRep,
                onInspect = { onSelectDiagnosticFuel(fuelRep.selectedFuelFilter) }
            )
        }
    }

    if (diag.findings.isNotEmpty()) {
        item(key = "diag_findings_header") {
            Text(
                text = "DIAGNÓSTICOS & INTERPRETAÇÕES (${diag.findings.size})",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary
                ),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(
            items = diag.findings,
            key = { "${it.id}_${ChartsUiSectionTagHelper.slug(it.fuelName)}" }
        ) { finding ->
            DiagnosticFindingCard(
                finding = finding,
                onClick = { onSelectFindingDetail(finding) }
            )
        }
    }

    // Histórico de Diagnósticos e Situações Normalizadas (integração Central de Alertas)
    item(key = "diag_history_section") {
        DiagnosticHistoryAndAlertsPanel(
            activeAlerts = uiState.activeConsumptionAlerts,
            normalizedAlerts = uiState.normalizedConsumptionAlerts,
            onNavigateToAlerts = onNavigateToAlerts
        )
    }
}

@Composable
private fun DiagnosticTrendBanner(
    trendType: DiagnosticTrendType,
    trendSummary: String
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (trendColor, icon) = when (trendType) {
        DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT -> StatusGreen to Icons.AutoMirrored.Filled.TrendingUp
        DiagnosticTrendType.PROGRESSIVE_DROP -> Color(0xFFFF5252) to Icons.AutoMirrored.Filled.TrendingDown
        DiagnosticTrendType.PROGRESSIVE_COST_INCREASE -> Color(0xFFFFB800) to Icons.AutoMirrored.Filled.TrendingUp
        DiagnosticTrendType.ISOLATED_OSCILLATION -> Color(0xFFFFB800) to Icons.Filled.Timeline
        DiagnosticTrendType.STABLE -> fuelTheme.primary to Icons.Filled.CheckCircle
        DiagnosticTrendType.INSUFFICIENT_DATA -> Color(0xFF94A3B8) to Icons.Filled.Info
    }

    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = trendColor,
        hasAccentSeam = true,
        contentPadding = PaddingValues(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "TENDÊNCIA: ${trendType.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                if (trendSummary.isNotBlank()) {
                    Text(
                        text = trendSummary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.5.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun PerFuelDiagnosticCard(
    report: ConsumptionDiagnosticReport,
    onInspect: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val sevColor = resolveDiagnosticVisualColor(report.severity, report.isPositiveTrend, fuelTheme.primary)
    val badgeLabel = resolveDiagnosticVisualLabel(report.severity, report.isPositiveTrend)
    val slug = ChartsUiSectionTagHelper.slug(report.selectedFuelFilter)

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = report.severity == DiagnosticSeverity.ALERT,
        testTag = "diag_per_fuel_card_$slug"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onInspect),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.selectedFuelFilter.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
                Surface(
                    color = sevColor.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, sevColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "$badgeLabel • ${report.analyzedCyclesCount}c",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (report.severity == DiagnosticSeverity.INSUFFICIENT_DATA) {
                Text(
                    text = report.summaryDescription,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "HISTÓRICO",
                        value = report.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "RECENTE",
                        value = report.recentAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = fuelTheme.highlight,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "CUSTO/KM",
                        value = report.historicalAvgCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}" } ?: "--",
                        accent = sevColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text(
                    text = "${report.trendType.label}: ${report.trendSummary}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                )
            }
        }
    }
}

@Composable
private fun DiagnosticFindingCard(
    finding: DiagnosticFinding,
    onClick: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val fColor = resolveDiagnosticVisualColor(finding.severity, finding.isPositive, fuelTheme.primary)
    val badgeLabel = resolveDiagnosticVisualLabel(finding.severity, finding.isPositive)
    val slugFuel = ChartsUiSectionTagHelper.slug(finding.fuelName.ifBlank { "geral" })

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = finding.severity == DiagnosticSeverity.ALERT,
        testTag = "diag_finding_${finding.id}_$slugFuel"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = fColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, fColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = badgeLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (finding.fuelName.isNotBlank()) {
                        Surface(
                            color = blendDarkCrystalTint(fuelTheme.primary, 0.24f, alpha = 0.80f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, fuelTheme.primary.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = finding.fuelName.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                finding.percentDifference?.let { diff ->
                    Text(
                        text = Formatters.formatSignedPercent(diff),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        finding.severity == DiagnosticSeverity.NORMAL && finding.isPositive ->
                            Icons.AutoMirrored.Filled.TrendingUp
                        finding.severity == DiagnosticSeverity.NORMAL -> Icons.Filled.CheckCircle
                        else -> Icons.Filled.Warning
                    },
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = finding.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }

            Text(
                text = finding.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, color = TextPrimary)
            )

            if (finding.observedResultText.isNotBlank() && finding.historicalReferenceText.isNotBlank()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "OBSERVADO",
                        value = finding.observedResultText,
                        accent = fColor,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "REFERÊNCIA",
                        value = finding.historicalReferenceText,
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(8.dp)
            ) {
                Text(
                    text = "Orientação: ${finding.recommendation}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${finding.cyclesUsedCount} ciclo(s) • ${finding.periodLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "VER BASE DE DADOS ›",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = TextPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun DiagnosticHistoryAndAlertsPanel(
    activeAlerts: List<AlertRecordEntity>,
    normalizedAlerts: List<AlertRecordEntity>,
    onNavigateToAlerts: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "diag_history_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "HISTÓRICO & SITUAÇÕES NORMALIZADAS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                }
            }

            if (activeAlerts.isEmpty() && normalizedAlerts.isEmpty()) {
                Text(
                    text = "Nenhum alerta de consumo registrado ou normalizado no histórico até o momento.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
                )
            } else {
                if (activeAlerts.isNotEmpty()) {
                    Text(
                        text = "ALERTAS DE CONSUMO ATIVOS (${activeAlerts.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.sp
                        )
                    )
                    activeAlerts.forEach { alert ->
                        HistoryAlertRow(alert = alert, isNormalized = false)
                    }
                }
                if (normalizedAlerts.isNotEmpty()) {
                    Text(
                        text = "SITUAÇÕES NORMALIZADAS / RESOLVIDAS (${normalizedAlerts.size})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.sp
                        )
                    )
                    normalizedAlerts.forEach { alert ->
                        HistoryAlertRow(alert = alert, isNormalized = true)
                    }
                }
            }

            AutovexIndustrialButton(
                text = "ABRIR CENTRAL DE ALERTAS",
                icon = Icons.Filled.Notifications,
                type = IndustrialButtonType.STEEL_SECONDARY,
                onClick = onNavigateToAlerts,
                height = 44.dp,
                testTag = "btn_diag_open_alerts_center"
            )
        }
    }
}

@Composable
private fun HistoryAlertRow(
    alert: AlertRecordEntity,
    isNormalized: Boolean
) {
    val accent = if (isNormalized) StatusGreen else Color(0xFFFFB800)
    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = alert.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (isNormalized) {
                        "Normalizado em ${Formatters.formatShortDate(alert.resolvedAt ?: alert.createdAt)}"
                    } else {
                        "Desde ${Formatters.formatShortDate(alert.createdAt)}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                )
            }
            Text(
                text = alert.description,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
            )
        }
    }
}

@Composable
internal fun DiagnosticFindingDetailDialog(
    finding: DiagnosticFinding,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = resolveDiagnosticVisualColor(finding.severity, finding.isPositive, fuelTheme.primary)

    // Mantém Dialog especializado com AutovexMetallicPanel porque a lista LazyColumn não pode
    // ser aninhada na Column com verticalScroll de AutovexDialog sem violar restrições de altura.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            AutovexMetallicPanel(
                cutCornerSize = 12.dp,
                hasRivets = true,
                hasOrangeBottomGlow = true,
                accentColor = accent,
                testTag = "dialog_diagnostic_finding_detail",
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { paneTitle = finding.title }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = resolveDiagnosticVisualLabel(finding.severity, finding.isPositive).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                        )
                        Text(
                            text = finding.title.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier.semantics { heading() }
                        )
                    }

                    AutovexGlassDivider(accentColor = accent)

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .testTag("diag_detail_dialog_list"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            DetailItemRow("Combustível analisado", finding.fuelName.ifBlank { "Geral" })
                            DetailItemRow("Resultado observado", finding.observedResultText.ifBlank { "--" })
                            DetailItemRow("Referência histórica", finding.historicalReferenceText.ifBlank { "--" })
                            DetailItemRow(
                                "Diferença percentual",
                                finding.percentDifference?.let { Formatters.formatSignedPercent(it) } ?: "--"
                            )
                            DetailItemRow("Quantidade de ciclos", "${finding.cyclesUsedCount} ciclo(s) completo(s)")
                            DetailItemRow("Período considerado", finding.periodLabel)
                            DetailItemRow("Motivo estatístico", finding.triggerReason.ifBlank { finding.description })
                            DetailItemRow("Orientação ao usuário", finding.recommendation)
                        }

                        if (finding.dataBasisCycles.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "BASE REAL DE CICLOS UTILIZADA (${finding.dataBasisCycles.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                            }
                            items(finding.dataBasisCycles, key = { "snap_${it.cycleNumber}_${it.endTimestamp}" }) { snap ->
                                CycleSnapshotRow(snap = snap)
                            }
                        }
                    }

                    AutovexIndustrialButton(
                        text = "FECHAR",
                        type = IndustrialButtonType.ORANGE_PRIMARY,
                        accentColor = fuelTheme.primary,
                        onClick = onDismiss,
                        height = 44.dp,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "btn_close_diag_detail"
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailItemRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontSize = 9.5.sp,
                color = TextMuted
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = TextPrimary
            )
        )
    }
}

@Composable
private fun CycleSnapshotRow(snap: DiagnosticCycleSnapshot) {
    val fuelTheme = LocalFuelVisualTheme.current
    val windowColor = if (snap.isRecentWindow) fuelTheme.highlight else fuelTheme.primary
    val windowLabel = if (snap.isRecentWindow) "RECENTE" else "BASE"

    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = windowColor,
        hasAccentSeam = false,
        contentPadding = PaddingValues(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Ciclo #${snap.cycleNumber} • ${Formatters.formatShortDate(snap.endTimestamp)} • $windowLabel",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 9.5.sp
                    )
                )
                Text(
                    text = "${Formatters.formatNumber(snap.distanceKm, 0)} km • ${Formatters.formatLiters(snap.totalLiters)} • ${snap.stationName}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        color = TextSecondary
                    )
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${Formatters.formatNumber(snap.kmPerLiter, 2)} km/L",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OxaniumFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    ),
                    maxLines = 1,
                    softWrap = false
                )
                Text(
                    text = "R$ ${Formatters.formatNumber(snap.costPerKm, 2)}/km",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = TextSecondary
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
