package com.example.features.fuel

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.BreakEvenPairInsight
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.FuelSmartSimulatorEngine
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.SimulatedFuelOptionResult
import com.example.domain.model.SimulatorReliabilityLevel
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.theme.BrushedMetalBorder
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.max

@Composable
fun FuelSmartSimulatorPanel(
    simulatorState: FuelSimulatorUiState,
    onPriceChanged: (fuelNameOrKey: String, priceRaw: String) -> Unit,
    onDesiredLitersChanged: (String) -> Unit,
    onDesiredDistanceChanged: (String) -> Unit,
    onIntendedFuelChanged: (String) -> Unit,
    onToggleAdditionalFuels: () -> Unit,
    onResetSimulator: () -> Unit,
    modifier: Modifier = Modifier
) {
    val report = simulatorState.report
    val baselinesByKey = report.baselinesByFuel.associateBy { it.fuelKey }

    val primaryFuels = listOf(
        FuelTypeCatalog.GASOLINA_COMUM,
        FuelTypeCatalog.GASOLINA_ADITIVADA,
        FuelTypeCatalog.ETANOL
    )
    val secondaryBaseFuels = listOf(
        FuelTypeCatalog.DIESEL_S10,
        FuelTypeCatalog.DIESEL_S500,
        FuelTypeCatalog.GNV
    )
    val primaryKeys = primaryFuels.map { ChartsAdvancedAnalytics.fuelKey(it) }.toSet()
    val secondaryKeys = secondaryBaseFuels.map { ChartsAdvancedAnalytics.fuelKey(it) }.toSet()
    val extraHistoricalFuels = report.baselinesByFuel
        .filter { it.fuelKey !in primaryKeys && it.fuelKey !in secondaryKeys }
        .map { it.fuelName }
    val allAdditionalFuels = secondaryBaseFuels + extraHistoricalFuels

    val intendedChoices = (primaryFuels + secondaryBaseFuels + extraHistoricalFuels).distinctBy {
        ChartsAdvancedAnalytics.fuelKey(it)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("fuel_smart_simulator_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Painel de Entradas da Simulação Temporária
        AutovexMetallicPanel(
            cutCornerSize = 12.dp,
            hasOrangeBottomGlow = true,
            testTag = "fuel_simulator_inputs_card"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            imageVector = Icons.Filled.Calculate,
                            contentDescription = "Simulador inteligente",
                            tint = NeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "SIMULADOR INTELIGENTE DE ABASTECIMENTO",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary,
                                    fontSize = 13.sp
                                )
                            )
                            Text(
                                text = "Temporário • Sem regra dos 70% • Zero gravação no banco",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = NeonCyan,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }

                    TextButton(
                        onClick = onResetSimulator,
                        modifier = Modifier.testTag("btn_reset_fuel_simulator")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RestartAlt,
                            contentDescription = "Limpar simulação",
                            tint = IndustrialOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIMPAR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = IndustrialOrange
                            )
                        )
                    }
                }

                Text(
                    text = "PREÇOS ATUAIS NO POSTO (R$/L ou m³)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        letterSpacing = 0.7.sp
                    )
                )

                primaryFuels.forEach { fuelName ->
                    val fuelKey = ChartsAdvancedAnalytics.fuelKey(fuelName)
                    val baseline = baselinesByKey[fuelKey]
                    SimulatorFuelPriceRow(
                        fuelName = fuelName,
                        value = simulatorState.fuelPricesRawByKey[fuelKey].orEmpty(),
                        baselineAvgKmL = baseline?.historicalAvgKmPerLiter,
                        baselineCyclesCount = baseline?.validCyclesCount ?: 0,
                        onValueChange = { raw -> onPriceChanged(fuelName, raw) }
                    )
                }

                // Expandir combustíveis adicionais (Diesel, GNV, customizados)
                AutovexRaisedButton(
                    onClick = onToggleAdditionalFuels,
                    modifier = Modifier.fillMaxWidth(),
                    accentColor = NeonCyan,
                    cutCornerSize = 6.dp,
                    extrudeX = 3.dp,
                    extrudeY = 4.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    testTag = "btn_toggle_simulator_extra_fuels"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (simulatorState.showAdditionalFuels) {
                                "Ocultar Diesel, GNV e outros combustíveis"
                            } else {
                                "Incluir Diesel, GNV e outros (${allAdditionalFuels.size})"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(
                            imageVector = if (simulatorState.showAdditionalFuels) {
                                Icons.Filled.ExpandLess
                            } else {
                                Icons.Filled.ExpandMore
                            },
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = simulatorState.showAdditionalFuels) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        allAdditionalFuels.forEach { fuelName ->
                            val fuelKey = ChartsAdvancedAnalytics.fuelKey(fuelName)
                            val baseline = baselinesByKey[fuelKey]
                            SimulatorFuelPriceRow(
                                fuelName = fuelName,
                                value = simulatorState.fuelPricesRawByKey[fuelKey].orEmpty(),
                                baselineAvgKmL = baseline?.historicalAvgKmPerLiter,
                                baselineCyclesCount = baseline?.validCyclesCount ?: 0,
                                onValueChange = { raw -> onPriceChanged(fuelName, raw) }
                            )
                        }
                    }
                }

                // Litros desejados e Distância de comparação
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimulatorNumericField(
                        value = simulatorState.desiredLitersRaw,
                        onValueChange = onDesiredLitersChanged,
                        label = "Litros / Vol. desejado",
                        placeholder = "Ex: 40",
                        testTag = "sim_input_desired_liters",
                        modifier = Modifier.weight(1f)
                    )
                    SimulatorNumericField(
                        value = simulatorState.desiredDistanceRaw,
                        onValueChange = onDesiredDistanceChanged,
                        label = "Distância ref. (km)",
                        placeholder = "100",
                        testTag = "sim_input_desired_distance",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!report.litersError.isNullOrBlank() || !report.distanceError.isNullOrBlank()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0x35FF3300))
                            .border(1.dp, Color(0xFFFF5533), RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        report.litersError?.let {
                            Text(text = it, color = Color(0xFFFF9999), fontSize = 11.sp)
                        }
                        report.distanceError?.let {
                            Text(text = it, color = Color(0xFFFF9999), fontSize = 11.sp)
                        }
                    }
                }

                Text(
                    text = "COMBUSTÍVEL PRETENDIDO (BASE DE ORÇAMENTO)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        fontSize = 10.sp
                    )
                )
                LazyRow(
                    modifier = Modifier.testTag("sim_intended_fuel_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(intendedChoices) { fuel ->
                        val isSelected = ChartsAdvancedAnalytics.fuelKey(fuel) ==
                            ChartsAdvancedAnalytics.fuelKey(simulatorState.intendedFuelName)
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isSelected) IndustrialOrange.copy(alpha = 0.24f) else Color(0xFF19202B)
                                )
                                .border(
                                    1.dp,
                                    if (isSelected) IndustrialOrange else BrushedMetalBorder.copy(alpha = 0.55f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onIntendedFuelChanged(fuel) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("sim_intended_${ChartsUiSectionTagHelper.slug(fuel)}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = fuel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) IndustrialOrange else TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }

        // 2. Resumo Vencedor Econômico
        report.bestOptionSummary?.let { summary ->
            SimulatorBestOptionBanner(
                bestFuelName = report.bestOptionFuelName ?: "",
                summary = summary
            )
        }

        // 3. Comparativo Visual de R$/km (Barras Leves)
        val comparableResults = report.results.filter { it.isComparable && it.costPerKm != null }
        if (comparableResults.isNotEmpty()) {
            SimulatorCostPerKmBarsCard(
                comparable = comparableResults,
                distanceKm = report.desiredDistanceKm
            )
        }

        // 4. Cards Individuais por Combustível (sempre isolados por combustível)
        report.results.forEach { result ->
            SimulatorFuelResultCard(
                result = result,
                distanceKm = report.desiredDistanceKm,
                desiredLiters = report.desiredLiters,
                referenceBudgetReais = report.referenceBudgetReais
            )
        }

        // 5. Ponto de Equilíbrio Real (Break-Even sem regra dos 70%)
        if (report.breakEvenInsights.isNotEmpty()) {
            SimulatorBreakEvenSection(insights = report.breakEvenInsights)
        }

        // 6. Notas de Transparência
        AutovexMetallicPanel(
            cutCornerSize = 8.dp,
            hasOrangeBottomGlow = false,
            hasRivets = false,
            testTag = "fuel_simulator_transparency_card"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "CRITÉRIOS DO SIMULADOR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = NeonCyan
                        )
                    )
                }
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        report.transparencyNotes.forEach { note ->
                            Text(
                                text = "• $note",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatorFuelPriceRow(
    fuelName: String,
    value: String,
    baselineAvgKmL: Double?,
    baselineCyclesCount: Int,
    onValueChange: (String) -> Unit
) {
    val slug = ChartsUiSectionTagHelper.slug(fuelName)
    val hintText = when {
        baselineAvgKmL != null && baselineCyclesCount >= FuelSmartSimulatorEngine.MIN_RELIABLE_CYCLES ->
            "Histórico real: ${Formatters.formatNumber(baselineAvgKmL, 2)} km/L ($baselineCyclesCount ciclos)"
        baselineAvgKmL != null && baselineCyclesCount > 0 ->
            "Amostra parcial: ${Formatters.formatNumber(baselineAvgKmL, 2)} km/L ($baselineCyclesCount/${FuelSmartSimulatorEngine.MIN_RELIABLE_CYCLES} ciclos)"
        else ->
            "Sem ciclos fechados exclusivos registrados"
    }

    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SimulatorNumericField(
            value = value,
            onValueChange = onValueChange,
            label = "$fuelName (R$/L)",
            placeholder = "Ex: 5.89",
            testTag = "sim_price_input_$slug"
        )
        Text(
            text = hintText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                color = if (baselineAvgKmL != null) NeonCyan else TextMuted
            )
        )
    }
}

@Composable
private fun SimulatorNumericField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp)) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF5A6B7E))) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = NeonCyan,
            unfocusedBorderColor = Color(0xFF384656),
            focusedContainerColor = Color(0xFF161C24),
            unfocusedContainerColor = Color(0xFF11161E),
            focusedTextColor = TextPrimary,
            unfocusedTextColor = Color(0xFFD6E2EE),
            focusedLabelColor = NeonCyan,
            unfocusedLabelColor = TextSecondary
        ),
        shape = CutCornerShape(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun SimulatorBestOptionBanner(
    bestFuelName: String,
    summary: String
) {
    Surface(
        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
        color = Color(0xFF0E2118),
        border = BorderStroke(1.2.dp, StatusGreen.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("fuel_simulator_winner_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Melhor opção econômica",
                tint = StatusGreen,
                modifier = Modifier.size(22.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "MELHOR RELAÇÃO CUSTO/KM: ${bestFuelName.uppercase()}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = StatusGreen
                    )
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun SimulatorCostPerKmBarsCard(
    comparable: List<SimulatedFuelOptionResult>,
    distanceKm: Double?
) {
    val maxCostKm = max(comparable.maxOfOrNull { it.costPerKm ?: 0.0 } ?: 1.0, 0.01)

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "fuel_simulator_bars_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = null,
                    tint = IndustrialOrange,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "COMPARATIVO VISUAL (CUSTO POR KM)",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = IndustrialOrange
                    )
                )
            }

            val barRevealKey = remember(comparable) { comparable.map { "${it.fuelName}:${it.costPerKm}" } }
            comparable.forEachIndexed { idx, item ->
                val costKm = item.costPerKm ?: return@forEachIndexed
                val fraction = (costKm / maxCostKm).toFloat().coerceIn(0.08f, 1f)
                val barColor = if (item.isBestEconomicOption) StatusGreen else NeonCyan

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.fuelName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${Formatters.formatCurrency(costKm)}/km" +
                                (item.estimatedCostForDistance?.let { distCost ->
                                    val distStr = distanceKm?.let { Formatters.formatNumber(it, 0) } ?: "100"
                                    " • ${Formatters.formatCurrency(distCost)}/$distStr km"
                                } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        )
                    }

                    AutovexCinematicHorizontalBar(
                        fraction = fraction,
                        color = barColor,
                        index = idx,
                        totalCount = comparable.size,
                        revealKey = barRevealKey,
                        isHighlighted = item.isBestEconomicOption,
                        height = 10.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulatorFuelResultCard(
    result: SimulatedFuelOptionResult,
    distanceKm: Double?,
    desiredLiters: Double?,
    referenceBudgetReais: Double?
) {
    val reliabilityColor = when (result.reliability) {
        SimulatorReliabilityLevel.RELIABLE -> if (result.isBestEconomicOption) StatusGreen else NeonCyan
        SimulatorReliabilityLevel.LOW_SAMPLE -> StatusAmber
        SimulatorReliabilityLevel.UNAVAILABLE -> SteelHighlight
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = result.isBestEconomicOption,
        hasRivets = false,
        testTag = "sim_result_card_${ChartsUiSectionTagHelper.slug(result.fuelName)}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.fuelName.uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = result.reliabilityNote,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = reliabilityColor,
                            fontSize = 10.sp
                        )
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (result.isBestEconomicOption) {
                        SimBadge(text = "MAIS ECONÔMICO", color = StatusGreen)
                    }
                    if (result.isIntendedFuel) {
                        SimBadge(text = "PRETENDIDO", color = IndustrialOrange)
                    }
                }
            }

            if (result.isComparable && result.costPerKm != null && result.historicalAvgKmPerLiter != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SimMetricTile(
                        label = "Custo real/km",
                        value = "${Formatters.formatCurrency(result.costPerKm)}/km",
                        accent = if (result.isBestEconomicOption) StatusGreen else NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                    SimMetricTile(
                        label = "Média do veículo",
                        value = "${Formatters.formatNumber(result.historicalAvgKmPerLiter, 2)} km/L",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }

                val distLabel = distanceKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "100 km"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    result.estimatedCostForDistance?.let { distCost ->
                        SimMetricTile(
                            label = "Gasto p/ $distLabel",
                            value = Formatters.formatCurrency(distCost),
                            accent = IndustrialOrange,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    result.estimatedDistanceForLiters?.let { distLiters ->
                        val litersStr = desiredLiters?.let { Formatters.formatNumber(it, 1) } ?: "--"
                        SimMetricTile(
                            label = "Autonomia ($litersStr L)",
                            value = "${Formatters.formatNumber(distLiters, 0)} km",
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (result.estimatedFillTotalCost != null || result.estimatedDistanceForBudget != null) {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = NeonCyan,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            result.estimatedFillTotalCost?.let { fillCost ->
                                Text(
                                    text = "Valor simulado na bomba: ${Formatters.formatCurrency(fillCost)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                            if (result.estimatedDistanceForBudget != null && referenceBudgetReais != null) {
                                Text(
                                    text = "Com o mesmo gasto de ${Formatters.formatCurrency(referenceBudgetReais)}: roda ~${Formatters.formatNumber(result.estimatedDistanceForBudget, 0)} km",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonCyan,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }

                if (!result.isBestEconomicOption && result.savingsVsBestPercent != null && result.savingsVsBestPercent > 0.1) {
                    val diffStr = result.costDifferenceForDistance?.let {
                        " (+${Formatters.formatCurrency(it)} em $distLabel)"
                    }.orEmpty()
                    Text(
                        text = "${Formatters.formatNumber(result.savingsVsBestPercent, 1)}% mais caro por km frente à melhor opção$diffStr.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = StatusAmber,
                            fontSize = 11.sp
                        )
                    )
                }
            } else {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = reliabilityColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = reliabilityColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = result.unavailableReason
                                ?: "Informe o preço e conclua ciclos puros deste combustível para comparar.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatorBreakEvenSection(insights: List<BreakEvenPairInsight>) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "fuel_simulator_breakeven_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "PONTO DE EQUILÍBRIO REAL (SEM REGRA DOS 70%)",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = NeonCyan
                )
            )
            insights.forEach { insight ->
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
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
                                text = insight.title,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Teto: ${Formatters.formatCurrency(insight.breakEvenPricePerLiter)}/L (${Formatters.formatNumber(insight.actualRatioPercent, 1)}%)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = IndustrialOrange
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Text(
                            text = insight.explanation,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SimMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(9.dp)
    ) {
        val valueFontSize = when {
            value.length >= 14 -> 11.sp
            value.length >= 11 -> 12.sp
            else -> 13.5.sp
        }
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextMuted,
                    fontSize = 10.sp
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
