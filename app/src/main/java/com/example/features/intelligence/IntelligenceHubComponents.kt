package com.example.features.intelligence

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.ConsumptionFinancialImpact
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.domain.model.HubInsightCardModel
import com.example.domain.model.HubInsightCategory
import com.example.domain.model.HubInsightConfidence
import com.example.domain.model.HubInsightTone
import com.example.features.charts.FilterChipButton
import com.example.features.charts.SummaryBadgeCard
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

private fun resolveHubToneColor(tone: HubInsightTone, primary: Color): Color = when (tone) {
    HubInsightTone.ALERT -> Color(0xFFFF5252)
    HubInsightTone.ATTENTION -> Color(0xFFFFB800)
    HubInsightTone.POSITIVE -> StatusGreen
    HubInsightTone.NEUTRAL -> primary
    HubInsightTone.INSUFFICIENT -> Color(0xFF94A3B8)
}

private fun resolveConfidenceColor(confidence: HubInsightConfidence, primary: Color): Color = when (confidence) {
    HubInsightConfidence.HIGH -> StatusGreen
    HubInsightConfidence.MODERATE -> primary
    HubInsightConfidence.LOW -> Color(0xFFFFB800)
    HubInsightConfidence.INSUFFICIENT -> Color(0xFF94A3B8)
}

private fun resolveCategoryIcon(category: HubInsightCategory): ImageVector = when (category) {
    HubInsightCategory.CONSUMPTION -> Icons.Filled.LocalGasStation
    HubInsightCategory.FREQUENCY -> Icons.Filled.Schedule
    HubInsightCategory.MILEAGE -> Icons.Filled.DirectionsCar
    HubInsightCategory.COSTS -> Icons.Filled.AttachMoney
    HubInsightCategory.MAINTENANCE -> Icons.Filled.Build
    HubInsightCategory.EVOLUTION -> Icons.Filled.Timeline
}

internal fun LazyListScope.intelligenceHubTabItems(
    uiState: VehicleIntelligenceUiState,
    onSelectHubPeriod: (DiagnosticPeriodFilter) -> Unit,
    onSelectHubFuel: (String) -> Unit,
    onSelectHubCategory: (HubInsightCategory?) -> Unit
) {
    val hub = uiState.hub
    val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + hub.availableFuels
    val visibleInsights = if (uiState.hubCategoryFilter == null) {
        hub.insights
    } else {
        hub.insights.filter { it.category == uiState.hubCategoryFilter }
    }

    item(key = "hub_overview_panel") {
        val fuelTheme = LocalFuelVisualTheme.current
        val confColor = resolveConfidenceColor(hub.overallConfidence, fuelTheme.primary)
        val hasActiveAlerts = hub.insights.any { it.tone == HubInsightTone.ALERT }

        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = hasActiveAlerts,
            testTag = "hub_overview_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CENTRAL AUTOVEX INTELLIGENCE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontSize = 9.5.sp,
                                color = TextMuted
                            )
                        )
                        Text(
                            text = hub.overallHeadline.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                    }
                    Surface(
                        color = confColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, confColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "CONFIANÇA ${hub.overallConfidence.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = hub.overallSummary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        color = TextSecondary
                    )
                )

                // Resumo rápido de 3 indicadores-chave sem poluição visual
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryBadgeCard(
                        label = "KM RECONC.",
                        value = if (hub.reconciledMileage.hasReliableBaseline && hub.reconciledMileage.totalKm > 0.0) {
                            "${Formatters.formatNumber(hub.reconciledMileage.totalKm, 0)} km"
                        } else {
                            "--"
                        },
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "R$/KM REAL",
                        value = hub.realCostReport.periodCostPerKm?.let {
                            "R$ ${Formatters.formatNumber(it, 2)}"
                        } ?: "--",
                        accent = fuelTheme.highlight,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "CICLOS PUROS",
                        value = "${hub.diagnosticSummary.analyzedCyclesCount}",
                        accent = if (hub.diagnosticSummary.analyzedCyclesCount >= 3) StatusGreen else Color(0xFF94A3B8),
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = Color(0x45FFFFFF))

                Text(
                    text = "PERÍODO ANALISADO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DiagnosticPeriodFilter.entries, key = { "hub_period_${it.name}" }) { period ->
                        FilterChipButton(
                            label = period.label,
                            isSelected = uiState.hubPeriodFilter == period,
                            accentColor = fuelTheme.primary,
                            testTag = "hub_period_chip_${period.name.lowercase()}",
                            onClick = { onSelectHubPeriod(period) }
                        )
                    }
                }

                if (fuelChoices.size > 1) {
                    Text(
                        text = "COMBUSTÍVEL (CONSUMO E EVOLUÇÃO)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontSize = 9.5.sp,
                            color = TextMuted
                        )
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(fuelChoices, key = { "hub_fuel_$it" }) { fuel ->
                            val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                            val isSelected = if (isAll) {
                                ChartsAdvancedAnalytics.isAllFilter(uiState.hubFuelFilter)
                            } else {
                                ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(uiState.hubFuelFilter)
                            }
                            FilterChipButton(
                                label = if (isAll) "Todos" else fuel,
                                isSelected = isSelected,
                                accentColor = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent,
                                testTag = "hub_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                                onClick = { onSelectHubFuel(fuel) }
                            )
                        }
                    }
                }

                Text(
                    text = "FILTRAR PILAR DE INTELIGÊNCIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "hub_cat_all") {
                        FilterChipButton(
                            label = "Todos (${hub.insights.size})",
                            isSelected = uiState.hubCategoryFilter == null,
                            accentColor = fuelTheme.primary,
                            testTag = "hub_category_chip_all",
                            onClick = { onSelectHubCategory(null) }
                        )
                    }
                    items(HubInsightCategory.entries, key = { "hub_cat_${it.name}" }) { category ->
                        FilterChipButton(
                            label = category.shortLabel,
                            isSelected = uiState.hubCategoryFilter == category,
                            accentColor = fuelTheme.highlight,
                            testTag = "hub_category_chip_${category.name.lowercase()}",
                            onClick = { onSelectHubCategory(category) }
                        )
                    }
                }

                if (hub.linkedMaintenanceMirrorsExcludedCount > 0 ||
                    hub.deletedFuelExcludedCount > 0 ||
                    hub.deletedTripsExcludedCount > 0
                ) {
                    Text(
                        text = buildString {
                            append("Integridade: ")
                            val parts = mutableListOf<String>()
                            if (hub.linkedMaintenanceMirrorsExcludedCount > 0) {
                                parts.add("${hub.linkedMaintenanceMirrorsExcludedCount} espelho(s) de manutenção excluído(s) sem dupla contagem")
                            }
                            if (hub.deletedFuelExcludedCount > 0) {
                                parts.add("${hub.deletedFuelExcludedCount} abastecimento(s) excluído(s) ignorado(s)")
                            }
                            if (hub.deletedTripsExcludedCount > 0) {
                                parts.add("${hub.deletedTripsExcludedCount} viagem(ns) excluída(s) ignorada(s)")
                            }
                            append(parts.joinToString(" • "))
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = TextMuted
                        )
                    )
                }
            }
        }
    }

    // Bloco dedicado de impacto financeiro estimado em R$ (ciclos fechados puros, sem mistura de combustíveis)
    if (hub.consumptionFinancialImpacts.isNotEmpty() &&
        (uiState.hubCategoryFilter == null || uiState.hubCategoryFilter == HubInsightCategory.CONSUMPTION)
    ) {
        item(key = "hub_financial_impact_section") {
            ConsumptionFinancialImpactPanel(
                impacts = hub.consumptionFinancialImpacts,
                testTag = "hub_financial_impact_panel"
            )
        }
    }

    item(key = "hub_insights_header") {
        Text(
            text = "INSIGHTS CONSOLIDADOS (${visibleInsights.size}) • TOQUE PARA DETALHAR",
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Black,
                color = TextPrimary,
                fontSize = 11.sp
            ),
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    items(
        items = visibleInsights,
        key = { it.id }
    ) { insight ->
        HubStructuredInsightCard(insight = insight)
    }
}

/**
 * Painel reutilizável de Impacto Financeiro Estimado do Consumo em R$.
 * Pode ser exibido tanto na Central Unificada quanto na aba Diagnóstico.
 */
@Composable
internal fun ConsumptionFinancialImpactPanel(
    impacts: List<ConsumptionFinancialImpact>,
    testTag: String = "consumption_financial_impact_panel"
) {
    if (impacts.isEmpty()) return
    val fuelTheme = LocalFuelVisualTheme.current

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = impacts.any { it.isAboveBaselineSpend },
        testTag = testTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AttachMoney,
                        contentDescription = "Impacto financeiro do consumo",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "IMPACTO FINANCEIRO DO CONSUMO (R$)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "CICLOS FECHADOS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.sp,
                        color = TextMuted
                    )
                )
            }

            impacts.forEach { impact ->
                val impactColor = when {
                    impact.isAboveBaselineSpend -> Color(0xFFFFB800)
                    impact.isSaving -> StatusGreen
                    else -> fuelTheme.primary
                }
                val impactSign = when {
                    impact.isAboveBaselineSpend -> "+"
                    impact.isSaving -> "-"
                    else -> ""
                }
                val per1000Sign = when {
                    impact.efficiencyImpactPer1000KmReais > 0.01 -> "+"
                    impact.efficiencyImpactPer1000KmReais < -0.01 -> "-"
                    else -> ""
                }
                val slug = ChartsUiSectionTagHelper.slug(impact.fuelName)

                AutovexInsetField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("financial_impact_fuel_$slug"),
                    cutCornerSize = 6.dp,
                    accentColor = impactColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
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
                                    imageVector = if (impact.isSaving) {
                                        Icons.AutoMirrored.Filled.TrendingUp
                                    } else {
                                        Icons.AutoMirrored.Filled.TrendingDown
                                    },
                                    contentDescription = null,
                                    tint = impactColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = impact.fuelName.uppercase(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    )
                                )
                            }
                            Surface(
                                color = resolveConfidenceColor(impact.confidence, fuelTheme.primary).copy(alpha = 0.20f),
                                shape = RoundedCornerShape(5.dp),
                                border = BorderStroke(
                                    1.dp,
                                    resolveConfidenceColor(impact.confidence, fuelTheme.primary).copy(alpha = 0.6f)
                                )
                            ) {
                                Text(
                                    text = "CONF. ${impact.confidence.label.uppercase()} • ${impact.cyclesUsedCount}c",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryBadgeCard(
                                label = "JANELA RECENTE",
                                value = "$impactSign${Formatters.formatCurrency(abs(impact.efficiencyImpactReais))}",
                                accent = impactColor,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryBadgeCard(
                                label = "POR 1.000 KM",
                                value = "$per1000Sign${Formatters.formatCurrency(abs(impact.efficiencyImpactPer1000KmReais))}",
                                accent = impactColor,
                                modifier = Modifier.weight(1f)
                            )
                            SummaryBadgeCard(
                                label = "KM/L VAR.",
                                value = Formatters.formatSignedPercent(impact.kmLDeltaPercent),
                                accent = fuelTheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Text(
                            text = impact.summaryText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                color = TextPrimary
                            )
                        )

                        Text(
                            text = impact.methodologyNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                color = TextMuted
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HubStructuredInsightCard(
    insight: HubInsightCardModel
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val toneColor = resolveHubToneColor(insight.tone, fuelTheme.primary)
    val confColor = resolveConfidenceColor(insight.confidence, fuelTheme.primary)
    val icon = resolveCategoryIcon(insight.category)

    // Colapsado por padrão para leitura leve e escaneável no Moto E20
    var expanded by rememberSaveable(insight.id) { mutableStateOf(false) }

    val enterTransition = remember(motionEnabled) {
        if (motionEnabled) expandVertically() + fadeIn() else EnterTransition.None
    }
    val exitTransition = remember(motionEnabled) {
        if (motionEnabled) shrinkVertically() + fadeOut() else ExitTransition.None
    }

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = insight.tone == HubInsightTone.ALERT,
        testTag = "hub_insight_card_${insight.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) "Recolher detalhes do insight" else "Expandir detalhes do insight",
                        onClick = { expanded = !expanded }
                    )
                    .testTag("hub_insight_toggle_${insight.id}"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = blendDarkCrystalTint(toneColor, 0.24f, alpha = 0.85f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, toneColor.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = insight.category.shortLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = confColor.copy(alpha = 0.20f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, confColor.copy(alpha = 0.60f))
                        ) {
                            Text(
                                text = "CONF. ${insight.confidence.label.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Recolher" else "Expandir",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = insight.category.label,
                            tint = toneColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = insight.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = insight.headlineMetric,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Black,
                            color = toneColor
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                // 1. Conclusão sempre visível
                Text(
                    text = insight.conclusion,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        color = TextPrimary
                    )
                )
            }

            // Divulgação progressiva dos demais blocos estruturados
            AnimatedVisibility(
                visible = expanded,
                enter = enterTransition,
                exit = exitTransition
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (insight.supportingMetrics.isNotEmpty()) {
                        val metricRows = insight.supportingMetrics.chunked(2)
                        metricRows.forEach { rowPair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPair.forEach { (label, value) ->
                                    SummaryBadgeCard(
                                        label = label.uppercase(),
                                        value = value,
                                        accent = toneColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    HubInsightDetailBlock(
                        label = "2. DADOS UTILIZADOS",
                        text = insight.dataUsed,
                        accent = fuelTheme.primary
                    )

                    HubInsightDetailBlock(
                        label = "3. COMPARAÇÃO",
                        text = insight.comparison,
                        accent = fuelTheme.highlight
                    )

                    HubInsightDetailBlock(
                        label = "4. CONFIANÇA (${insight.confidence.label.uppercase()})",
                        text = insight.confidenceReason,
                        accent = confColor
                    )

                    HubInsightDetailBlock(
                        label = "5. RECOMENDAÇÃO",
                        text = insight.recommendation,
                        accent = toneColor,
                        hasSeam = true
                    )
                }
            }

            if (!expanded) {
                Text(
                    text = "TOQUE PARA VER DADOS, COMPARAÇÃO, CONFIANÇA E RECOMENDAÇÃO ›",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontSize = 9.sp,
                        color = TextMuted
                    )
                )
            }
        }
    }
}

@Composable
private fun HubInsightDetailBlock(
    label: String,
    text: String,
    accent: Color,
    hasSeam: Boolean = false
) {
    AutovexInsetField(
        modifier = Modifier.fillMaxWidth(),
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = hasSeam,
        contentPadding = PaddingValues(8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = TextMuted
                )
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            )
        }
    }
}
