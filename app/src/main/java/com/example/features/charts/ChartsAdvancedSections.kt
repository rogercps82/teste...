package com.example.features.charts

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import com.example.core.util.Formatters
import com.example.domain.model.BestResultRankingCard
import com.example.domain.model.ChartPeriodFilter
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.ConsumptionTrend
import com.example.domain.model.FuelComparisonMetrics
import com.example.domain.model.StationPerformanceMetrics
import com.example.ui.charts.CrystalPeriodComparisonCard
import com.example.ui.charts.MetricPolarity
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal fun LazyListScope.fuelComparisonSectionItems(
    uiState: ChartsUiState,
    onToggleComparisonFuel: (String) -> Unit
) {
    val comparison = uiState.advanced.fuelComparison
    val availableFuels = uiState.advanced.filterOptions.availableFuels
    val selectedKeys = comparison.selectedFuels.map { ChartsAdvancedAnalytics.fuelKey(it) }.toSet()

    item(key = "comparativo_selector") {
        val fuelTheme = LocalFuelVisualTheme.current
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "comparativo_selector_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartHeader(
                    title = "COMPARATIVO DE COMBUSTÍVEIS",
                    subtitle = "Selecione 2 ou mais combustíveis para comparar consumo real e R$/km",
                    icon = Icons.AutoMirrored.Filled.CompareArrows,
                    accentColor = fuelTheme.primary
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("comparativo_fuel_chips_row")
                ) {
                    items(availableFuels) { fuel ->
                        val selected = selectedKeys.contains(ChartsAdvancedAnalytics.fuelKey(fuel))
                        FilterChipButton(
                            label = fuel,
                            isSelected = selected,
                            accentColor = AutovexFuelPalette.forFuelName(fuel).accent,
                            testTag = "compare_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onToggleComparisonFuel(fuel) }
                        )
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = if (comparison.bestEconomicFuelName != null) fuelTheme.primary else Color(0xFFFFB800),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp),
                    testTag = "comparativo_verdict_banner"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = comparison.verdictMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Metodologia: o AUTOVEX avalia rentabilidade apenas com R$/km e km/L reais neste veículo, sem regra fixa de 70% e sem definir vencedor somente pelo preço/L.",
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

    item(key = "chart_compare_kml") {
        val fuelTheme = LocalFuelVisualTheme.current
        val kmLBars = comparison.metrics
            .filter { it.avgKmPerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.fuelName,
                    value = it.avgKmPerLiter!!,
                    formattedValue = "${Formatters.formatNumber(it.avgKmPerLiter, 2)} km/L",
                    isHighlighted = it.fuelName == comparison.bestConsumptionFuelName,
                    subtitle = "${it.validCyclesCount} ciclo(s) válido(s)"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "CONSUMO MÉDIO REAL POR COMBUSTÍVEL (KM/L)",
            subtitle = "Somente ciclos homogêneos completos (ciclos mistos excluídos)",
            icon = Icons.Filled.Speed,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = kmLBars,
            legendLabel = "Melhor consumo km/L",
            emptyMessage = "Sem ciclos fechados homogêneos para comparar km/L entre combustíveis neste recorte.",
            testTag = "chart_compare_kml"
        )
    }

    item(key = "chart_compare_cost_km") {
        val fuelTheme = LocalFuelVisualTheme.current
        val costKmBars = comparison.metrics
            .filter { it.costPerKm != null }
            .map {
                val diffText = it.costDiffVsBestPercent?.let { diff ->
                    if (diff <= 0.05) "Menor custo/km real" else "+${Formatters.formatNumber(diff, 1)}% mais caro/km"
                } ?: ""
                ComparisonBarDatum(
                    label = it.fuelName,
                    value = it.costPerKm!!,
                    formattedValue = "R$ ${Formatters.formatNumber(it.costPerKm, 2)}/km",
                    isHighlighted = it.isBestEconomic,
                    subtitle = diffText
                )
            }
        HorizontalComparisonBarsPanel(
            title = "CUSTO REAL POR QUILÔMETRO (R$/KM)",
            subtitle = "Menor R$/km indica melhor rentabilidade comprovada no veículo",
            icon = Icons.Filled.AttachMoney,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = costKmBars,
            legendLabel = "Melhor rentabilidade (menor R$/km)",
            emptyMessage = "Complete ciclos homogêneos em 2 ou mais combustíveis para comparar custo real por quilômetro.",
            testTag = "chart_compare_cost_km"
        )
    }

    item(key = "chart_compare_price_liter") {
        val fuelTheme = LocalFuelVisualTheme.current
        val priceBars = comparison.metrics
            .filter { it.avgPricePerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.fuelName,
                    value = it.avgPricePerLiter!!,
                    formattedValue = "R$ ${Formatters.formatNumber(it.avgPricePerLiter, 2)}/L",
                    isHighlighted = it.fuelName == comparison.lowestPriceFuelName,
                    subtitle = "${it.entriesCount} abastecimento(s) • ${Formatters.formatLiters(it.totalLiters)}"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "PREÇO MÉDIO POR LITRO (R$/L) & GASTO",
            subtitle = "Referência de bomba — menor R$/L não garante menor R$/km",
            icon = Icons.Filled.LocalGasStation,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.highlight,
            bars = priceBars,
            legendLabel = "Menor preço médio/L",
            emptyMessage = "Nenhum abastecimento registrado para os combustíveis selecionados neste recorte.",
            testTag = "chart_compare_price_liter"
        )
    }

    item(key = "chart_compare_total_spent") {
        val fuelTheme = LocalFuelVisualTheme.current
        val spentBars = comparison.metrics
            .filter { it.totalSpent > 0.0 }
            .map {
                ComparisonBarDatum(
                    label = it.fuelName,
                    value = it.totalSpent,
                    formattedValue = Formatters.formatCurrency(it.totalSpent),
                    isHighlighted = it.isBestEconomic,
                    subtitle = Formatters.formatLiters(it.totalLiters)
                )
            }
        HorizontalComparisonBarsPanel(
            title = "GASTO TOTAL POR COMBUSTÍVEL",
            subtitle = "Total investido no período e posto selecionados",
            icon = Icons.Filled.AttachMoney,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = spentBars,
            legendLabel = "Combustível mais econômico",
            emptyMessage = "Sem gastos no período para os combustíveis selecionados.",
            testTag = "chart_compare_total_spent"
        )
    }

    items(comparison.metrics, key = { "compare_card_${it.fuelName}" }) { metric ->
        FuelComparisonDetailCard(metric = metric)
    }
}

@Composable
private fun FuelComparisonDetailCard(metric: FuelComparisonMetrics) {
    val fuelSpec = AutovexFuelPalette.forFuelName(metric.fuelName)
    val accent = if (metric.isBestEconomic) fuelSpec.accent else fuelSpec.glow
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = metric.isBestEconomic,
        testTag = "compare_card_${ChartsUiSectionTagHelper.slug(metric.fuelName)}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = metric.fuelName.uppercase(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                if (metric.isBestEconomic) {
                    Text(
                        text = "MENOR R$/KM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.sp
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(fuelSpec.accent.copy(alpha = 0.28f))
                            .border(1.dp, fuelSpec.glow.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "CONSUMO REAL",
                    value = metric.avgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Indisponível",
                    accent = fuelSpec.accent,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "CUSTO / KM",
                    value = metric.costPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                    accent = fuelSpec.accent,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "PREÇO MÉDIO",
                    value = metric.avgPricePerLiter?.let { "R$ ${Formatters.formatNumber(it, 2)}/L" } ?: "--",
                    accent = fuelSpec.glow,
                    modifier = Modifier.weight(1f)
                )
            }

            val diffCostText = metric.costDiffVsBestPercent?.let { pct ->
                if (pct <= 0.05) "0,0% (Referência R$/km)" else "+${Formatters.formatNumber(pct, 1)}% no R$/km"
            } ?: "R$/km indisponível sem ciclos fechados"
            val diffKmLText = metric.kmPerLiterDiffVsBestPercent?.let { pct ->
                if (pct >= -0.05) "referência km/L" else "${Formatters.formatNumber(pct, 1)}% rendimento km/L"
            } ?: ""
            val diffPriceText = metric.priceDiffVsLowestPercent?.let { pct ->
                if (pct <= 0.05) "menor preço/L" else "+${Formatters.formatNumber(pct, 1)}% preço/L"
            } ?: ""

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = accent,
                hasAccentSeam = false,
                contentPadding = PaddingValues(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Litros: ${Formatters.formatLiters(metric.totalLiters)} • Gasto: ${Formatters.formatCurrency(metric.totalSpent)} • ${metric.validCyclesCount} ciclo(s) válido(s)",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                    )
                    Text(
                        text = listOfNotNull(
                            "Diferença: $diffCostText",
                            diffKmLText.takeIf { it.isNotEmpty() },
                            diffPriceText.takeIf { it.isNotEmpty() }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                    )
                    if (metric.mixedCyclesExcludedCount > 0) {
                        Text(
                            text = "${metric.mixedCyclesExcludedCount} ciclo(s) misto(s) excluído(s) para não distorcer a média pura deste combustível.",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary)
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.individualFuelSectionItems(
    uiState: ChartsUiState,
    onSelectIndividualFuel: (String) -> Unit
) {
    val individual = uiState.advanced.individualAnalysis
    val availableFuels = uiState.advanced.filterOptions.availableFuels

    val selectedFuelSpec = AutovexFuelPalette.forFuelName(individual.selectedFuel)

    item(key = "individual_selector") {
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "individual_selector_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartHeader(
                    title = "ANÁLISE INDIVIDUAL",
                    subtitle = "Desempenho detalhado e histórico exclusivo de ${individual.selectedFuel}",
                    icon = Icons.Filled.LocalGasStation,
                    accentColor = selectedFuelSpec.accent
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("individual_fuel_chips_row")
                ) {
                    items(availableFuels) { fuel ->
                        val isSelected = ChartsAdvancedAnalytics.fuelKey(fuel) ==
                            ChartsAdvancedAnalytics.fuelKey(individual.selectedFuel)
                        FilterChipButton(
                            label = fuel,
                            isSelected = isSelected,
                            accentColor = AutovexFuelPalette.forFuelName(fuel).accent,
                            testTag = "individual_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onSelectIndividualFuel(fuel) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "MÉDIA HISTÓRICA",
                        value = individual.historicalAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = selectedFuelSpec.accent,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "NO PERÍODO",
                        value = individual.periodAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--",
                        accent = selectedFuelSpec.accent,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "CUSTO / KM",
                        value = individual.periodCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                        accent = selectedFuelSpec.glow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "PREÇO MÉDIO",
                        value = individual.periodAvgPricePerLiter?.let { "R$ ${Formatters.formatNumber(it, 2)}/L" } ?: "--",
                        accent = selectedFuelSpec.accent,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "VOLUME TOTAL",
                        value = Formatters.formatLiters(individual.periodTotalLiters),
                        accent = selectedFuelSpec.accent,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "GASTO PERÍODO",
                        value = Formatters.formatCurrency(individual.periodTotalSpent),
                        accent = selectedFuelSpec.glow,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val vsHistText = individual.vsHistoricalKmLPercent?.let {
                        "${if (it >= 0) "+" else ""}${Formatters.formatNumber(it, 1)}%"
                    } ?: "--"
                    val vsPrevKmLText = individual.vsPreviousPeriodKmLPercent?.let {
                        "${if (it >= 0) "+" else ""}${Formatters.formatNumber(it, 1)}%"
                    } ?: "--"
                    val vsPrevCostText = individual.vsPreviousPeriodCostKmPercent?.let {
                        "${if (it >= 0) "+" else ""}${Formatters.formatNumber(it, 1)}%"
                    } ?: "--"
                    SummaryBadgeCard(
                        label = "VS HISTÓRICO",
                        value = vsHistText,
                        accent = if ((individual.vsHistoricalKmLPercent ?: 0.0) >= 0.0) Color(0xFF28E07A) else Color(0xFFFF7A00),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "VS PERÍODO ANT.",
                        value = vsPrevKmLText,
                        accent = if ((individual.vsPreviousPeriodKmLPercent ?: 0.0) >= 0.0) selectedFuelSpec.accent else Color(0xFFFF7A00),
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "Δ R$/KM ANT.",
                        value = vsPrevCostText,
                        accent = if ((individual.vsPreviousPeriodCostKmPercent ?: 0.0) <= 0.0) Color(0xFF28E07A) else Color(0xFFFF5252),
                        modifier = Modifier.weight(1f)
                    )
                }

                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = if (individual.hasReliableEvaluation) selectedFuelSpec.accent else Color(0xFFFFB800),
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp),
                    testTag = "individual_intelligent_evaluation"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "AVALIAÇÃO INTELIGENTE DO COMBUSTÍVEL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TextMuted
                            )
                        )
                        Text(
                            text = individual.evaluationHeadline.ifBlank { individual.trendStatus.label },
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = TextPrimary
                            )
                        )
                        individual.evaluationDetails.forEach { detail ->
                            Text(
                                text = "• $detail",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                            )
                        }
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = selectedFuelSpec.accent,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val periodBestTxt = individual.periodBestCycleKmPerLiter?.let {
                            "${Formatters.formatNumber(it, 2)} km/L (${Formatters.formatShortDate(individual.periodBestCycleDateMs ?: 0L)})"
                        } ?: "--"
                        val periodWorstTxt = individual.periodWorstCycleKmPerLiter?.let {
                            "${Formatters.formatNumber(it, 2)} km/L (${Formatters.formatShortDate(individual.periodWorstCycleDateMs ?: 0L)})"
                        } ?: "--"
                        val bestCycleTxt = individual.bestCycleKmPerLiter?.let {
                            "${Formatters.formatNumber(it, 2)} km/L (${Formatters.formatShortDate(individual.bestCycleDateMs ?: 0L)})"
                        } ?: "Nenhum ciclo puro completo ainda"
                        val worstCycleTxt = individual.worstCycleKmPerLiter?.let {
                            "${Formatters.formatNumber(it, 2)} km/L (${Formatters.formatShortDate(individual.worstCycleDateMs ?: 0L)})"
                        } ?: "Nenhum ciclo puro completo ainda"
                        val bestPeriodTxt = if (individual.bestYieldPeriodLabel != null && individual.bestYieldPeriodKmPerLiter != null) {
                            "${individual.bestYieldPeriodLabel}: ${Formatters.formatNumber(individual.bestYieldPeriodKmPerLiter, 2)} km/L (${individual.bestYieldPeriodCyclesCount} ciclo(s))"
                        } else {
                            "Dados insuficientes entre períodos"
                        }
                        val trendColor = when (individual.trendStatus) {
                            ConsumptionTrend.IMPROVING -> Color(0xFF28E07A)
                            ConsumptionTrend.STABLE -> selectedFuelSpec.accent
                            ConsumptionTrend.WORSENING -> Color(0xFFFF5252)
                            ConsumptionTrend.INSUFFICIENT_DATA -> Color(0xFFFFB800)
                        }
                        val trendSuffix = individual.trendDeltaPercent?.let { delta ->
                            " (${if (delta >= 0) "+" else ""}${Formatters.formatNumber(delta, 1)}%)"
                        } ?: ""

                        Text(
                            text = "No período: Melhor $periodBestTxt • Pior $periodWorstTxt",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                        )
                        Text(
                            text = "Melhor resultado histórico: $bestCycleTxt",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextPrimary)
                        )
                        Text(
                            text = "Pior resultado histórico: $worstCycleTxt",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextSecondary)
                        )
                        Text(
                            text = "Melhor período de rendimento: $bestPeriodTxt",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextPrimary)
                        )
                        Text(
                            text = "Tendência: ${individual.trendStatus.label}$trendSuffix",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.testTag("individual_trend_badge")
                        )
                        if (individual.cycleVariations.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "VARIAÇÃO ENTRE CICLOS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    color = TextPrimary
                                )
                            )
                            individual.cycleVariations.takeLast(4).forEach { variation ->
                                val deltaLabel = variation.deltaPercent?.let { pct ->
                                    val sign = if (pct >= 0) "+" else ""
                                    " ($sign${Formatters.formatNumber(pct, 1)}%)"
                                } ?: " (base)"
                                Text(
                                    text = "• Ciclo #${variation.cycleNumber} (${Formatters.formatShortDate(variation.dateMs)}): ${Formatters.formatNumber(variation.kmPerLiter, 2)} km/L$deltaLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                                )
                            }
                        }
                        if (individual.mixedCyclesInPeriod > 0) {
                            Text(
                                text = "${individual.mixedCyclesInPeriod} ciclo(s) misto(s) ignorado(s) no cálculo de km/L de ${individual.selectedFuel}.",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "chart_individual_consumption") {
        LineChartPanel(
            title = "EVOLUÇÃO DO CONSUMO — ${individual.selectedFuel.uppercase()}",
            subtitle = "Ciclos puros concluídos no recorte selecionado",
            icon = Icons.Filled.Speed,
            accentColor = selectedFuelSpec.accent,
            points = individual.consumptionPoints,
            valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
            legendText = "km/L (${individual.selectedFuel})",
            emptyMessage = "Necessário ao menos 2 ciclos homogêneos completos com ${individual.selectedFuel} no período.",
            testTag = "chart_individual_consumption"
        )
    }

    item(key = "chart_individual_price") {
        LineChartPanel(
            title = "EVOLUÇÃO DO PREÇO/L — ${individual.selectedFuel.uppercase()}",
            subtitle = "Preço unitário pago nos abastecimentos deste combustível",
            icon = Icons.AutoMirrored.Filled.ShowChart,
            accentColor = selectedFuelSpec.glow,
            points = individual.pricePoints,
            valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/L" },
            legendText = "R$/L (${individual.selectedFuel})",
            emptyMessage = "Necessário ao menos 2 abastecimentos de ${individual.selectedFuel} no período.",
            testTag = "chart_individual_price"
        )
    }

    item(key = "chart_individual_periods") {
        val periodBars = individual.periodSummaries
            .filter { it.avgKmPerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.periodLabel,
                    value = it.avgKmPerLiter!!,
                    formattedValue = "${Formatters.formatNumber(it.avgKmPerLiter, 2)} km/L",
                    isHighlighted = it.periodLabel == individual.bestYieldPeriodLabel,
                    subtitle = "${it.validCyclesCount} ciclo(s) • R$ ${Formatters.formatNumber(it.costPerKm ?: 0.0, 2)}/km"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "DESEMPENHO ENTRE PERÍODOS — ${individual.selectedFuel.uppercase()}",
            subtitle = "Comparativo rápido de rendimento por janela temporal",
            icon = Icons.Filled.CalendarToday,
            baseColor = selectedFuelSpec.accent.copy(alpha = 0.56f),
            highlightColor = selectedFuelSpec.accent,
            bars = periodBars,
            legendLabel = "Melhor período",
            emptyMessage = "Sem ciclos fechados para comparar períodos de ${individual.selectedFuel}.",
            testTag = "chart_individual_periods"
        )
    }
}

internal fun LazyListScope.stationPerformanceSectionItems(
    uiState: ChartsUiState,
    onSelectStationSectionFuel: (String) -> Unit
) {
    val stationReport = uiState.advanced.stationPerformance
    val fuelOptions = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + uiState.advanced.filterOptions.availableFuels

    item(key = "postos_selector") {
        val fuelTheme = LocalFuelVisualTheme.current
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "postos_selector_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartHeader(
                    title = "DESEMPENHO POR POSTO",
                    subtitle = "Comparativo real entre postos — sem atribuição indevida de ciclos mistos",
                    icon = Icons.Filled.Storefront,
                    accentColor = fuelTheme.primary
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("postos_fuel_chips_row")
                ) {
                    items(fuelOptions) { fuel ->
                        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                        val selected = if (isAll) {
                            ChartsAdvancedAnalytics.isAllFilter(stationReport.selectedFuelFilter)
                        } else {
                            ChartsAdvancedAnalytics.fuelKey(fuel) ==
                                ChartsAdvancedAnalytics.fuelKey(stationReport.selectedFuelFilter)
                        }
                        FilterChipButton(
                            label = if (isAll) "Todos" else fuel,
                            isSelected = selected,
                            accentColor = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent,
                            testTag = "station_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onSelectStationSectionFuel(fuel) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBadgeCard(
                        label = "MELHOR EFICIÊNCIA",
                        value = stationReport.bestEfficiencyStation ?: "Insuficiente",
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "MENOR R$/KM",
                        value = stationReport.lowestCostPerKmStation ?: "Insuficiente",
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryBadgeCard(
                        label = "MENOR R$/L",
                        value = stationReport.lowestAvgPriceStation ?: "Insuficiente",
                        accent = fuelTheme.highlight,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (stationReport.verdictMessage.isNotBlank()) {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = if (stationReport.hasSufficientSampleForWinner) fuelTheme.primary else Color(0xFFFFB800),
                        hasAccentSeam = !stationReport.hasSufficientSampleForWinner,
                        contentPadding = PaddingValues(10.dp),
                        testTag = "postos_verdict_banner"
                    ) {
                        Text(
                            text = stationReport.verdictMessage,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                color = TextPrimary
                            )
                        )
                    }
                }

                if (stationReport.mixedStationCycles.isNotEmpty()) {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = fuelTheme.primary,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp),
                        testTag = "postos_mixed_cycles_notice"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = ChartsAdvancedAnalytics.MIXED_STATIONS_LABEL,
                                    tint = TextPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${ChartsAdvancedAnalytics.MIXED_STATIONS_LABEL} (${stationReport.mixedStationCycles.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TextPrimary
                                    )
                                )
                            }
                            Text(
                                text = "Ciclos que envolveram postos diferentes não são atribuídos a nenhum posto individual para manter a integridade do rendimento.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = TextSecondary)
                            )
                            stationReport.mixedStationCycles.take(3).forEach { mixed ->
                                Text(
                                    text = "• Ciclo #${mixed.cycleNumber} (${Formatters.formatNumber(mixed.kmPerLiter, 2)} km/L): ${mixed.involvedStationsLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    item(key = "chart_station_kml") {
        val fuelTheme = LocalFuelVisualTheme.current
        val stationKmLBars = stationReport.stations
            .filter { it.avgKmPerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.stationName,
                    value = it.avgKmPerLiter!!,
                    formattedValue = "${Formatters.formatNumber(it.avgKmPerLiter, 2)} km/L",
                    isHighlighted = it.isBestEfficiency,
                    subtitle = "${it.validCyclesCount} ciclo(s) puro(s) • ${it.refuelCount} abastecimento(s)"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "RENDIMENTO COMPROVADO POR POSTO (KM/L)",
            subtitle = "Considera exclusivamente ciclos completos realizados integralmente no mesmo posto",
            icon = Icons.Filled.Speed,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = stationKmLBars,
            legendLabel = "Melhor eficiência",
            emptyMessage = "Nenhum ciclo completo exclusivo de um único posto neste período/combustível.",
            testTag = "chart_station_kml"
        )
    }

    item(key = "chart_station_cost_km") {
        val fuelTheme = LocalFuelVisualTheme.current
        val stationCostBars = stationReport.stations
            .filter { it.costPerKm != null }
            .map {
                ComparisonBarDatum(
                    label = it.stationName,
                    value = it.costPerKm!!,
                    formattedValue = "R$ ${Formatters.formatNumber(it.costPerKm, 2)}/km",
                    isHighlighted = it.isLowestCostPerKm,
                    subtitle = "${it.validCyclesCount} ciclo(s) puro(s) • Melhor: ${it.bestCycleKmPerLiter?.let { b -> "${Formatters.formatNumber(b, 2)} km/L" } ?: "--"}"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "CUSTO REAL POR QUILÔMETRO POR POSTO (R$/KM)",
            subtitle = "Menor R$/km indica melhor economia real comprovada (independente do preço/L)",
            icon = Icons.Filled.AttachMoney,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = stationCostBars,
            legendLabel = "Menor custo/km",
            emptyMessage = "Complete ciclos fechados exclusivos no mesmo posto para comparar R$/km real.",
            testTag = "chart_station_cost_km"
        )
    }

    item(key = "chart_station_price") {
        val fuelTheme = LocalFuelVisualTheme.current
        val stationPriceBars = stationReport.stations
            .filter { it.avgPricePerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.stationName,
                    value = it.avgPricePerLiter!!,
                    formattedValue = "R$ ${Formatters.formatNumber(it.avgPricePerLiter, 2)}/L",
                    isHighlighted = it.isLowestAvgPrice,
                    subtitle = "${it.refuelCount} abastecimento(s) • ${Formatters.formatLiters(it.totalLiters)}"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "PREÇO MÉDIO POR POSTO (R$/L)",
            subtitle = "Abastecimentos sem nome aparecem como POSTO NÃO INFORMADO",
            icon = Icons.Filled.LocalGasStation,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.highlight,
            bars = stationPriceBars,
            legendLabel = "Menor preço médio/L",
            emptyMessage = "Nenhum abastecimento registrado neste recorte para agrupar por posto.",
            testTag = "chart_station_price"
        )
    }

    items(stationReport.stations, key = { "station_card_${it.stationName}" }) { station ->
        StationDetailCard(station = station)
    }
}

@Composable
private fun StationDetailCard(station: StationPerformanceMetrics) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = station.isBestEfficiency || station.isLowestCostPerKm,
        testTag = "station_card_${ChartsUiSectionTagHelper.slug(station.stationName)}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = station.stationName,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                Text(
                    text = "${station.refuelCount} abast.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        color = TextSecondary
                    )
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadgeCard(
                    label = "KM/L PURO",
                    value = station.avgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Sem ciclo puro",
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "R$/KM PURO",
                    value = station.costPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "--",
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                SummaryBadgeCard(
                    label = "PREÇO MÉDIO",
                    value = station.avgPricePerLiter?.let { "R$ ${Formatters.formatNumber(it, 2)}/L" } ?: "--",
                    accent = fuelTheme.highlight,
                    modifier = Modifier.weight(1f)
                )
            }

            val bestCycleStr = station.bestCycleKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Indisponível"
            val worstCycleStr = station.worstCycleKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Indisponível"
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Litros: ${Formatters.formatLiters(station.totalLiters)} • Total: ${Formatters.formatCurrency(station.totalSpent)} • Melhor: $bestCycleStr • Pior: $worstCycleStr (${station.validCyclesCount} ciclo(s) puro(s))",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = TextSecondary)
                    )
                    if (station.reliabilityNote.isNotBlank()) {
                        Text(
                            text = station.reliabilityNote,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                color = TextSecondary
                            )
                        )
                    }
                    if (station.periodYieldEvolution.isNotEmpty()) {
                        val evolutionText = station.periodYieldEvolution.joinToString(" → ") { pt ->
                            val costTxt = pt.costPerKm?.let { " (R$ ${Formatters.formatNumber(it, 2)}/km)" } ?: ""
                            "${pt.periodLabel}: ${Formatters.formatNumber(pt.avgKmPerLiter, 2)} km/L$costTxt"
                        }
                        Text(
                            text = "Evolução: $evolutionText",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextPrimary)
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.periodComparisonSectionItems(
    uiState: ChartsUiState,
    onSelectPeriodSectionFuel: (String) -> Unit,
    onSelectPeriodCompareTargets: (ChartPeriodFilter, ChartPeriodFilter) -> Unit
) {
    val report = uiState.advanced.periodComparison
    val fuelOptions = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + uiState.advanced.filterOptions.availableFuels
    val delta = report.delta

    item(key = "periodos_selector") {
        val fuelTheme = LocalFuelVisualTheme.current
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "periodos_selector_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartHeader(
                    title = "ANÁLISE POR PERÍODO",
                    subtitle = "Compare desempenho do mesmo combustível em diferentes janelas temporais",
                    icon = Icons.Filled.CalendarToday,
                    accentColor = fuelTheme.primary
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("periodos_fuel_chips_row")
                ) {
                    items(fuelOptions) { fuel ->
                        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                        val selected = if (isAll) {
                            ChartsAdvancedAnalytics.isAllFilter(report.selectedFuelFilter)
                        } else {
                            ChartsAdvancedAnalytics.fuelKey(fuel) ==
                                ChartsAdvancedAnalytics.fuelKey(report.selectedFuelFilter)
                        }
                        FilterChipButton(
                            label = if (isAll) "Todos" else fuel,
                            isSelected = selected,
                            accentColor = if (isAll) fuelTheme.primary else AutovexFuelPalette.forFuelName(fuel).accent,
                            testTag = "period_fuel_chip_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onSelectPeriodSectionFuel(fuel) }
                        )
                    }
                }

                Text(
                    text = "PERÍODO A (PRINCIPAL)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChartPeriodFilter.entries) { filter ->
                        FilterChipButton(
                            label = filter.label,
                            isSelected = report.periodASelection == filter,
                            accentColor = fuelTheme.primary,
                            testTag = "period_a_chip_${filter.name.lowercase()}",
                            onClick = { onSelectPeriodCompareTargets(filter, report.periodBSelection) }
                        )
                    }
                }

                Text(
                    text = "PERÍODO B (REFERÊNCIA)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ChartPeriodFilter.entries) { filter ->
                        FilterChipButton(
                            label = filter.label,
                            isSelected = report.periodBSelection == filter,
                            accentColor = fuelTheme.primary,
                            testTag = "period_b_chip_${filter.name.lowercase()}",
                            onClick = { onSelectPeriodCompareTargets(report.periodASelection, filter) }
                        )
                    }
                }

                if (delta != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("period_delta_card"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "COMPARADOR INTELIGENTE: ${delta.periodALabel} vs ${delta.periodBLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = TextPrimary
                            )
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Consumo Médio Real",
                            periodALabel = delta.periodALabel,
                            periodBLabel = delta.periodBLabel,
                            valueA = report.periodARow?.avgKmPerLiter,
                            valueB = report.periodBRow?.avgKmPerLiter,
                            polarity = MetricPolarity.HIGHER_IS_BETTER,
                            valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                            deltaAbsFormatter = { d -> "${if (d >= 0) "+" else ""}${Formatters.formatNumber(d, 2)} km/L" },
                            testTag = "period_cmp_kml"
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Custo Real por Quilômetro",
                            periodALabel = delta.periodALabel,
                            periodBLabel = delta.periodBLabel,
                            valueA = report.periodARow?.costPerKm,
                            valueB = report.periodBRow?.costPerKm,
                            polarity = MetricPolarity.LOWER_IS_BETTER,
                            valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/km" },
                            deltaAbsFormatter = { d -> "${if (d >= 0) "+" else ""}R$ ${Formatters.formatNumber(d, 2)}/km" },
                            testTag = "period_cmp_cost_km"
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Preço Médio por Litro",
                            periodALabel = delta.periodALabel,
                            periodBLabel = delta.periodBLabel,
                            valueA = report.periodARow?.avgPricePerLiter,
                            valueB = report.periodBRow?.avgPricePerLiter,
                            polarity = MetricPolarity.LOWER_IS_BETTER,
                            valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/L" },
                            deltaAbsFormatter = { d -> "${if (d >= 0) "+" else ""}R$ ${Formatters.formatNumber(d, 2)}/L" },
                            testTag = "period_cmp_price_l"
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Total Gasto no Recorte",
                            periodALabel = delta.periodALabel,
                            periodBLabel = delta.periodBLabel,
                            valueA = report.periodARow?.totalSpent,
                            valueB = report.periodBRow?.totalSpent,
                            polarity = MetricPolarity.NEUTRAL,
                            valueFormatter = { Formatters.formatCurrency(it) },
                            deltaAbsFormatter = { d -> "${if (d >= 0) "+" else ""}${Formatters.formatCurrency(d)}" },
                            testTag = "period_cmp_total_spent"
                        )
                    }
                }
            }
        }
    }

    item(key = "chart_period_comparison") {
        val fuelTheme = LocalFuelVisualTheme.current
        val periodBars = report.rows
            .filter { it.avgKmPerLiter != null }
            .map {
                ComparisonBarDatum(
                    label = it.periodLabel,
                    value = it.avgKmPerLiter!!,
                    formattedValue = "${Formatters.formatNumber(it.avgKmPerLiter, 2)} km/L",
                    isHighlighted = it.periodLabel == report.bestPeriodLabel,
                    subtitle = "${it.validCyclesCount} ciclo(s) • ${Formatters.formatCurrency(it.totalSpent)}"
                )
            }
        HorizontalComparisonBarsPanel(
            title = "CONSUMO MÉDIO POR PERÍODO",
            subtitle = "Somente ciclos completos concluídos dentro de cada janela",
            icon = Icons.Filled.Speed,
            baseColor = fuelTheme.secondary.copy(alpha = 0.72f),
            highlightColor = fuelTheme.primary,
            bars = periodBars,
            legendLabel = "Melhor período",
            emptyMessage = "Sem ciclos concluídos para comparar períodos neste filtro.",
            testTag = "chart_period_comparison"
        )
    }

    items(report.rows, key = { "period_row_${it.periodKey}" }) { row ->
        val fuelTheme = LocalFuelVisualTheme.current
        AutovexMetallicPanel(
            cutCornerSize = 8.dp,
            hasOrangeBottomGlow = row.periodLabel == report.bestPeriodLabel,
            testTag = "period_row_${row.periodKey.lowercase()}"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = row.periodLabel.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "${row.validCyclesCount} ciclo(s) • ${row.entriesCount} abast.",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                    )
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Consumo: ${row.avgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"} • " +
                                "R$/km: ${row.costPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}" } ?: "--"} • " +
                                "Preço/L: ${row.avgPricePerLiter?.let { "R$ ${Formatters.formatNumber(it, 2)}" } ?: "--"}",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = TextPrimary)
                        )
                        Text(
                            text = "Litros: ${Formatters.formatLiters(row.totalLiters)} • Total gasto: ${Formatters.formatCurrency(row.totalSpent)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                        )
                    }
                }
            }
        }
    }
}

internal fun LazyListScope.bestResultsRankingsSectionItems(uiState: ChartsUiState) {
    val rankings = uiState.advanced.bestResultsRankings
    val cards = listOf(
        rankings.lowestCostPerKmFuel,
        rankings.bestConsumptionFuel,
        rankings.bestProvenStation,
        rankings.lowestCostPerKmStation,
        rankings.bestYieldPeriod,
        rankings.lowestAvgPricePerLiter
    )

    item(key = "rankings_header") {
        val fuelTheme = LocalFuelVisualTheme.current
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "rankings_header_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChartHeader(
                    title = "MELHORES RESULTADOS",
                    subtitle = "Rankings independentes com validação de amostra mínima",
                    icon = Icons.Filled.EmojiEvents,
                    accentColor = fuelTheme.primary
                )
                Text(
                    text = "Amostra mínima: ≥ ${ChartsAdvancedAnalytics.MIN_CYCLES_FOR_RANKING} ciclos completos homogêneos para consumo/rentabilidade e ≥ ${ChartsAdvancedAnalytics.MIN_ENTRIES_FOR_PRICE_RANKING} abastecimentos para preço/L.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                )
            }
        }
    }

    items(cards, key = { it.id }) { card ->
        RankingCardPanel(card = card)
    }

    item(key = "charts_methodology") {
        AutovexMetallicPanel(
            cutCornerSize = 8.dp,
            hasOrangeBottomGlow = false,
            testTag = "charts_methodology_panel"
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Metodologia AUTOVEX",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "TRANSPARÊNCIA DE CÁLCULO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "• Consumo real (km/L) e custo/km usam exclusivamente ciclos fechados (Tanque Cheio → Tanque Cheio), acumulando parciais sem duplicar litros nem gastos.\n" +
                            "• Ciclos em aberto não são misturados com ciclos concluídos.\n" +
                            "• Menor preço/L ≠ melhor rentabilidade: a decisão econômica usa o R$/km real medido no próprio veículo.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                    )
                }
            }
        }
    }
}

@Composable
private fun RankingCardPanel(card: BestResultRankingCard) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = card.hasSufficientSample,
        testTag = card.id
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = card.title.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = TextPrimary
                    ),
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${card.sampleCount} ${card.sampleUnitLabel}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontSize = 10.sp,
                        color = if (card.hasSufficientSample) TextPrimary else TextMuted
                    )
                )
            }

            if (card.hasSufficientSample && card.winnerName != null) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = card.winnerName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = card.primaryMetricText.orEmpty(),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = OxaniumFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = card.secondaryDetailText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.5.sp, color = TextSecondary)
                        )
                    }
                }
            } else {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = fuelTheme.secondary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = card.emptyOrInsufficientMessage,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = card.secondaryDetailText,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, color = TextMuted)
                        )
                    }
                }
            }
        }
    }
}
