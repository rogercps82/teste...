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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.FuelFamily
import com.example.domain.model.FuelFamilyRefuelStats
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.domain.model.FuelRefuelStatsReport
import com.example.domain.model.FuelSubtypeRefuelStats
import com.example.ui.animations.autovexPressScale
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

/**
 * Seção visual Dark Liquid-Glass / Neon Crystal de estatísticas de abastecimento
 * por família e por combustível específico (AUTOVEX 2.0 — Etapa 2-E).
 *
 * Consome exclusivamente FuelRefuelStatsReport gerado por FuelRefuelStatsEngine,
 * separando claramente abastecimentos registrados (completos + parciais) de ciclos
 * fechados de consumo, e permite tocar em qualquer categoria para abrir/filtrar o
 * histórico de abastecimentos preservando o período ativo.
 */
@Composable
fun FuelStatsByTypeSection(
    report: FuelRefuelStatsReport,
    activeFuelFilter: String = FuelRefuelStatsEngine.FILTER_ALL,
    onSelectFuelCategory: (fuelFilterToken: String) -> Unit,
    onClearFilter: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    sectionTestTag: String = "fuel_stats_by_type_section"
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var showSubtypeBreakdown by rememberSaveable { mutableStateOf(false) }

    val activeFamilies = remember(report) { report.activeFamilies }
    val activeSubtypes = remember(report) { report.activeSubtypes }
    val hasActiveCategoryFilter = !FuelRefuelStatsEngine.isAllFilter(activeFuelFilter)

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
                        imageVector = Icons.Filled.LocalGasStation,
                        contentDescription = "Estatísticas de abastecimentos por combustível",
                        tint = fuelTheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "ABASTECIMENTOS POR COMBUSTÍVEL",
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
                            text = "Período: ${report.periodLabel} • Toque para filtrar histórico",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("fuel_stats_period_subtitle")
                        )
                    }
                }

                if (hasActiveCategoryFilter && onClearFilter != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = fuelTheme.primary.copy(alpha = 0.22f),
                        border = BorderStroke(0.9.dp, fuelTheme.primary.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onClearFilter)
                            .testTag("btn_fuel_stats_clear_filter")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = "Limpar filtro de combustível",
                                tint = TextPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "LIMPAR",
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
                }
            }

            // Bloco 1: Visão Consolidada (Abastecimentos Registrados vs Ciclos Fechados separados)
            ConsolidatedRefuelOverviewCard(
                report = report,
                isAllSelected = !hasActiveCategoryFilter,
                accent = fuelTheme.primary,
                onClick = { onSelectFuelCategory(FuelRefuelStatsEngine.FILTER_ALL) }
            )

            if (report.invalidEntriesExcludedCount > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFB300).copy(alpha = 0.14f),
                    border = BorderStroke(0.8.dp, Color(0xFFFFB300).copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_stats_invalid_notice")
                ) {
                    Text(
                        text = "${report.invalidEntriesExcludedCount} registro(s) com categoria ou valores inválidos não foram contabilizados.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFFFFB300),
                            fontSize = 10.sp
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            if (activeFamilies.isEmpty()) {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("fuel_stats_empty_state")
                ) {
                    Text(
                        text = "Nenhum abastecimento válido registrado no período (${report.periodLabel}).",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    )
                }
            } else {
                // Bloco 2: Cards por Família de Combustível
                Text(
                    text = "POR FAMÍLIA DE COMBUSTÍVEL (${activeFamilies.size})",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.5.sp
                    )
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeFamilies.forEach { familyStats ->
                        val isFamilySelected = FuelRefuelStatsEngine.resolveFamilyFilter(activeFuelFilter) == familyStats.family
                        FuelFamilyStatsCard(
                            stats = familyStats,
                            isSelected = isFamilySelected,
                            onClick = { onSelectFuelCategory(familyStats.filterToken) }
                        )
                    }
                }

                // Bloco 3: Detalhamento por Combustível Específico (sob interação para leveza no Moto E20)
                if (activeSubtypes.isNotEmpty()) {
                    val toggleInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.16f, alpha = 0.68f),
                        border = BorderStroke(0.8.dp, Color(0x33FFFFFF)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = toggleInteraction,
                                indication = ripple(color = fuelTheme.primary.copy(alpha = 0.35f))
                            ) { showSubtypeBreakdown = !showSubtypeBreakdown }
                            .testTag("btn_toggle_fuel_subtypes")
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
                                    text = if (showSubtypeBreakdown) {
                                        "OCULTAR COMBUSTÍVEIS ESPECÍFICOS"
                                    } else {
                                        "DETALHAR POR COMBUSTÍVEL ESPECÍFICO (${activeSubtypes.size})"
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
                                    text = "Subtipos individuais com litros, gastos e ciclos fechados",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                )
                            }
                            Icon(
                                imageVector = if (showSubtypeBreakdown) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (showSubtypeBreakdown) {
                                    "Recolher detalhamento por combustível específico"
                                } else {
                                    "Expandir detalhamento por combustível específico"
                                },
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showSubtypeBreakdown) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fuel_stats_subtypes_container"),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            activeSubtypes.forEach { subtypeStats ->
                                val isSubtypeSelected =
                                    FuelRefuelStatsEngine.resolveSubtypeFilter(activeFuelFilter) == subtypeStats.subtype
                                FuelSubtypeStatsRowCard(
                                    stats = subtypeStats,
                                    isSelected = isSubtypeSelected,
                                    onClick = { onSelectFuelCategory(subtypeStats.filterToken) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsolidatedRefuelOverviewCard(
    report: FuelRefuelStatsReport,
    isAllSelected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = blendDarkCrystalTint(accent, mix = if (isAllSelected) 0.24f else 0.16f, alpha = 0.80f),
        border = BorderStroke(
            width = if (isAllSelected) 1.2.dp else 0.8.dp,
            color = if (isAllSelected) accent.copy(alpha = 0.78f) else Color(0x33FFFFFF)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .autovexPressScale(interactionSource)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag("fuel_stats_consolidated_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Linha Principal: Contagem de Abastecimentos em evidência + Litros/Gastos secundários
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                        .testTag("fuel_stats_total_refuels"),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "ABASTECIMENTOS REGISTRADOS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp,
                            color = TextMuted
                        )
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${report.totalRefuelsCount}",
                            style = AutovexNumericTypography.kpiValue.copy(
                                fontSize = 24.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = if (report.totalRefuelsCount == 1) "registro" else "registros",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            ),
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Text(
                        text = "${report.fullTankRefuelsCount} tanque cheio • ${report.partialRefuelsCount} parcial(is)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .semantics(mergeDescendants = true) {}
                        .testTag("fuel_stats_total_liters_spent")
                ) {
                    Text(
                        text = "${Formatters.formatNumber(report.totalLiters, 2)} L",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = Formatters.formatCurrency(report.totalSpent),
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = accent
                        )
                    )
                }
            }

            HorizontalDivider(color = Color(0x26FFFFFF))

            // Separação explícita: Ciclos Fechados de Consumo (sem misturar com contagem de abastecimentos)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {}
                    .testTag("fuel_stats_closed_cycles_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Loop,
                        contentDescription = "Ciclos fechados de consumo",
                        tint = TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Ciclos fechados válidos de consumo",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 10.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = report.closedConsumptionCyclesCount?.let { "$it fechado(s)" } ?: "Indisponível",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.Bold,
                        color = if (report.closedConsumptionCyclesCount != null) TextPrimary else TextMuted,
                        fontSize = 10.5.sp
                    )
                )
            }

            if (report.mixedFuelClosedCyclesCount > 0) {
                Text(
                    text = "Nota: ${report.mixedFuelClosedCyclesCount} ciclo(s) fechado(s) envolvem múltiplos combustíveis e não são atribuídos a uma única família.",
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
private fun FuelFamilyStatsCard(
    stats: FuelFamilyRefuelStats,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val familyAccent = remember(stats.family) { resolveFamilyAccent(stats.family) }
    val interactionSource = remember(stats.family) { MutableInteractionSource() }
    val activeSubtypesSummary = remember(stats.subtypes) {
        stats.subtypes
            .filter { it.refuelCount > 0 }
            .joinToString(" • ") { "${it.displayName}: ${it.refuelCount}" }
    }

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = blendDarkCrystalTint(familyAccent, mix = if (isSelected) 0.28f else 0.17f, alpha = 0.78f),
        border = BorderStroke(
            width = if (isSelected) 1.3.dp else 0.85.dp,
            color = if (isSelected) familyAccent.copy(alpha = 0.90f) else familyAccent.copy(alpha = 0.42f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .autovexPressScale(interactionSource)
            .clip(RoundedCornerShape(11.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = familyAccent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag("fuel_stats_family_${stats.family.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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
                            .background(familyAccent)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = stats.displayName.uppercase(),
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
                            text = "${Formatters.formatNumber(stats.shareOfTotalRefuelsPercent, 1)}% dos abastecimentos • ${stats.fullTankCount} cheio(s) / ${stats.partialCount} parcial(is)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Evidência na quantidade de abastecimentos
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stats.refuelCount} abast.",
                        style = AutovexNumericTypography.kpiValue.copy(
                            fontSize = 13.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = stats.closedConsumptionCyclesCount?.let { "$it ciclo(s) fechado(s)" }
                            ?: "Ciclos: indisponível",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                            fontSize = 9.sp
                        )
                    )
                }
            }

            // Posição secundária: Litros e Gastos
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.formatNumber(stats.totalLiters, 2)} L • ${Formatters.formatCurrency(stats.totalSpent)}",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = familyAccent,
                        fontSize = 10.5.sp
                    )
                )
                Text(
                    text = if (isSelected) "FILTRADO" else "VER HISTÓRICO ➔",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) familyAccent else TextMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp
                    )
                )
            }

            if (stats.subtypes.size > 1 && activeSubtypesSummary.isNotBlank()) {
                Text(
                    text = activeSubtypesSummary,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FuelSubtypeStatsRowCard(
    stats: FuelSubtypeRefuelStats,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val subtypeAccent = remember(stats.displayName) { FuelVisualTheme.fromFuelName(stats.displayName).primary }
    val interactionSource = remember(stats.subtype) { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = blendDarkCrystalTint(subtypeAccent, mix = if (isSelected) 0.26f else 0.14f, alpha = 0.72f),
        border = BorderStroke(
            width = if (isSelected) 1.2.dp else 0.75.dp,
            color = if (isSelected) subtypeAccent.copy(alpha = 0.88f) else Color(0x2EFFFFFF)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .autovexPressScale(interactionSource)
            .clip(RoundedCornerShape(9.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = subtypeAccent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag("fuel_stats_subtype_${stats.subtype.name.lowercase()}")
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stats.displayName,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Família ${stats.family.displayName} • ${stats.fullTankCount} cheio(s) / ${stats.partialCount} parcial(is)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontSize = 9.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${stats.refuelCount} abast.",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = stats.closedConsumptionCyclesCount?.let { "$it ciclo(s) fechado(s)" }
                            ?: "Ciclos: indisponível",
                        style = AutovexNumericTypography.tabularAmount.copy(
                            fontWeight = FontWeight.Medium,
                            color = TextSecondary,
                            fontSize = 9.sp
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${Formatters.formatNumber(stats.totalLiters, 2)} L • ${Formatters.formatCurrency(stats.totalSpent)}",
                    style = AutovexNumericTypography.tabularAmount.copy(
                        fontWeight = FontWeight.Medium,
                        color = subtypeAccent,
                        fontSize = 10.sp
                    )
                )
                Text(
                    text = if (isSelected) "FILTRADO" else "FILTRAR ➔",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) subtypeAccent else TextMuted,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.4.sp
                    )
                )
            }

            if (stats.customFuelLabels.isNotEmpty()) {
                Text(
                    text = "Registros agrupados: ${stats.customFuelLabels.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 9.5.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun resolveFamilyAccent(family: FuelFamily): Color {
    return when (family) {
        FuelFamily.GASOLINA -> FuelVisualTheme.fromFuelName("Gasolina Comum").primary
        FuelFamily.ETANOL -> FuelVisualTheme.fromFuelName("Etanol").primary
        FuelFamily.DIESEL -> FuelVisualTheme.fromFuelName("Diesel S10").primary
        FuelFamily.GNV -> FuelVisualTheme.fromFuelName("GNV").primary
        FuelFamily.OUTROS -> FuelVisualTheme.fromFuelName("Outros").primary
    }
}
