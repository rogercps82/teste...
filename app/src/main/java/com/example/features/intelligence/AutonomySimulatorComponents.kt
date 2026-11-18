package com.example.features.intelligence

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.AutonomyConfidenceLevel
import com.example.domain.model.AutonomyFuelSimulation
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.features.charts.FilterChipButton
import com.example.features.charts.SummaryBadgeCard
import com.example.ui.charts.draw3DSphericalNode
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

internal fun resolveAutonomyConfidenceColor(level: AutonomyConfidenceLevel): Color = when (level) {
    AutonomyConfidenceLevel.HIGH -> StatusGreen
    AutonomyConfidenceLevel.MODERATE -> NeonCyan
    AutonomyConfidenceLevel.LOW -> Color(0xFFFFB800)
    AutonomyConfidenceLevel.INSUFFICIENT_DATA -> Color(0xFFFF5252)
}

internal fun LazyListScope.autonomySimulationTabItems(
    uiState: VehicleIntelligenceUiState,
    onSelectAutonomyFuel: (String) -> Unit,
    onSelectAutonomyPeriod: (DiagnosticPeriodFilter) -> Unit,
    onSimulationLitersChanged: (String) -> Unit,
    onTripDistanceChanged: (String) -> Unit
) {
    val sim = uiState.autonomySimulation
    val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + sim.availableFuels
    val validation = sim.validation

    item(key = "autonomy_simulator_panel") {
        AutovexMetallicPanel(
            cutCornerSize = 10.dp,
            hasOrangeBottomGlow = true,
            testTag = "autonomy_overview_panel"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SIMULADOR DE AUTONOMIA REAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = IndustrialOrange
                            )
                        )
                        Text(
                            text = sim.periodLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                color = TextMuted
                            )
                        )
                    }
                    Surface(
                        color = NeonCyan.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = "ESTIMATIVA OFFLINE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = NeonCyan
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Filtro de combustível isolado
                Text(
                    text = "COMBUSTÍVEL DA SIMULAÇÃO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(fuelChoices) { fuel ->
                        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                        val isSelected = if (isAll) {
                            ChartsAdvancedAnalytics.isAllFilter(sim.selectedFuelFilter)
                        } else {
                            ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(sim.selectedFuelFilter)
                        }
                        FilterChipButton(
                            label = if (isAll) "Todos" else fuel,
                            isSelected = isSelected,
                            accentColor = NeonCyan,
                            testTag = "auto_fuel_${ChartsUiSectionTagHelper.slug(fuel)}",
                            onClick = { onSelectAutonomyFuel(fuel) }
                        )
                    }
                }

                // Filtro de período histórico
                Text(
                    text = "JANELA HISTÓRICA DE CONSUMO E PREÇO",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DiagnosticPeriodFilter.entries) { period ->
                        FilterChipButton(
                            label = period.label,
                            isSelected = sim.selectedPeriodFilter == period,
                            accentColor = IndustrialOrange,
                            testTag = "auto_period_${period.name.lowercase()}",
                            onClick = { onSelectAutonomyPeriod(period) }
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF202A38))

                // Entrada manual de litros disponíveis / simulados (nunca presumidos!)
                Text(
                    text = "1. QUANTIDADE DE COMBUSTÍVEL INFORMADA (L)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("10", "20", "30", "40")) { preset ->
                        FilterChipButton(
                            label = "$preset L",
                            isSelected = uiState.litersInput.trim() == preset,
                            accentColor = NeonCyan,
                            testTag = "auto_liters_chip_$preset",
                            onClick = { onSimulationLitersChanged(preset) }
                        )
                    }
                    if (sim.isTankConfigured) {
                        item(key = "tank_preset") {
                            val tankText = Formatters.formatNumber(sim.tankCapacityLiters, 1).replace(",", ".")
                            val normalizedTank = if (tankText.endsWith(".0")) tankText.dropLast(2) else tankText
                            FilterChipButton(
                                label = "Simular tanque (${Formatters.formatLiters(sim.tankCapacityLiters)})",
                                isSelected = uiState.litersInput.trim().replace(",", ".") == normalizedTank,
                                accentColor = IndustrialOrange,
                                testTag = "auto_liters_chip_tank",
                                onClick = { onSimulationLitersChanged(normalizedTank) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = uiState.litersInput,
                    onValueChange = onSimulationLitersChanged,
                    label = { Text("Litros para simular (ex.: 25)") },
                    placeholder = { Text("Informe manualmente os litros", color = TextMuted) },
                    isError = validation.litersError != null,
                    supportingText = validation.litersError?.let { err ->
                        {
                            Text(
                                text = err,
                                color = Color(0xFFFF6B6B),
                                modifier = Modifier.testTag("txt_autonomy_liters_error")
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color(0xFF3A4858),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        errorBorderColor = Color(0xFFFF5252)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_autonomy_liters")
                )

                val litersVal = validation.litersValue
                if (sim.isTankConfigured && litersVal != null && litersVal > sim.tankCapacityLiters) {
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = Color(0xFFFFB800),
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = null,
                                tint = Color(0xFFFFB800),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Valor simulado (${Formatters.formatLiters(litersVal)}) excede a capacidade cadastrada do tanque (${Formatters.formatLiters(sim.tankCapacityLiters)}).",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFFFD180)),
                                modifier = Modifier.testTag("txt_autonomy_tank_exceeded_note")
                            )
                        }
                    }
                }

                // Entrada de distância desejada para cálculo de litros e custo
                Text(
                    text = "2. DISTÂNCIA DESEJADA PARA TRAJETO (KM)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("100", "250", "500").forEach { preset ->
                        FilterChipButton(
                            label = "$preset km",
                            isSelected = uiState.tripDistanceInput.trim() == preset,
                            accentColor = IndustrialOrange,
                            testTag = "autonomy_dist_chip_$preset",
                            onClick = { onTripDistanceChanged(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = uiState.tripDistanceInput,
                    onValueChange = onTripDistanceChanged,
                    label = { Text("Distância desejada (km)") },
                    placeholder = { Text("Ex.: 300", color = TextMuted) },
                    isError = validation.distanceError != null,
                    supportingText = validation.distanceError?.let { err ->
                        {
                            Text(
                                text = err,
                                color = Color(0xFFFF6B6B),
                                modifier = Modifier.testTag("txt_autonomy_distance_error")
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color(0xFF3A4858),
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        errorBorderColor = Color(0xFFFF5252)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_autonomy_distance")
                )

                // Notas de transparência (nenhuma gravação, nenhuma adivinhação de tanque)
                sim.transparencyNotes.forEach { note ->
                    AutovexInsetField(
                        modifier = Modifier.fillMaxWidth(),
                        cutCornerSize = 6.dp,
                        accentColor = NeonCyan,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Filled.Info,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = note,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFB5C4D4))
                            )
                        }
                    }
                }
            }
        }
    }

    if (sim.fuelSimulations.isEmpty()) {
        item(key = "autonomy_empty") {
            AutovexMetallicPanel(
                cutCornerSize = 8.dp,
                hasOrangeBottomGlow = false,
                testTag = "autonomy_empty_panel"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "NENHUM HISTÓRICO DISPONÍVEL",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFB800)
                        )
                    )
                    Text(
                        text = "Registre abastecimentos de tanque cheio no módulo Combustível para habilitar a previsão de autonomia por tipo de combustível.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.5.sp)
                    )
                }
            }
        }
    } else {
        items(sim.fuelSimulations, key = { it.fuelName }) { item ->
            AutonomyFuelSimulationCard(
                item = item,
                hasValidLitersError = validation.litersError != null,
                hasValidDistanceError = validation.distanceError != null
            )
        }
    }
}

@Composable
private fun AutonomyFuelSimulationCard(
    item: AutonomyFuelSimulation,
    hasValidLitersError: Boolean,
    hasValidDistanceError: Boolean
) {
    val confColor = resolveAutonomyConfidenceColor(item.confidence)
    val slug = ChartsUiSectionTagHelper.slug(item.fuelName)

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = item.confidence == AutonomyConfidenceLevel.HIGH,
        testTag = "autonomy_fuel_card_$slug"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Cabeçalho: Combustível + Nível de confiança
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalGasStation,
                        contentDescription = null,
                        tint = IndustrialOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = item.fuelName.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        if (item.historicalPeriodLabel.isNotBlank()) {
                            Text(
                                text = "${item.validCyclesCount} ciclo(s) fechado(s) • ${item.historicalPeriodLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    color = TextMuted
                                )
                            )
                        }
                    }
                }
                Surface(
                    color = confColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, confColor),
                    modifier = Modifier.testTag("badge_confidence_$slug")
                ) {
                    Text(
                        text = item.confidence.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = confColor
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            if (item.confidence == AutonomyConfidenceLevel.INSUFFICIENT_DATA || item.historicalAvgKmPerLiter == null) {
                Text(
                    text = item.unavailableReason ?: "Dados insuficientes para prever autonomia com ${item.fuelName}.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFD6E2EE), fontSize = 11.5.sp),
                    modifier = Modifier.testTag("txt_unavailable_$slug")
                )
            } else {
                // Bloco 1: Consumo Histórico Real (distinto da estimativa)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryBadgeCard(
                        label = "HISTÓRICO REAL",
                        value = "${Formatters.formatNumber(item.historicalAvgKmPerLiter, 2)} km/L",
                        accent = IndustrialOrange,
                        modifier = Modifier.weight(1f)
                    )
                    val recentStr = item.recentAvgKmPerLiter?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "--"
                    SummaryBadgeCard(
                        label = "TENDÊNCIA RECENTE",
                        value = recentStr,
                        accent = NeonCyan,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Bloco 2: Previsão de Autonomia com os Litros Informados (barra gráfica mantida fora do baixo relevo)
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = NeonCyan,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AUTONOMIA ESTIMADA (${item.inputLiters?.let { Formatters.formatLiters(it) } ?: "informe litros"})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TextMuted,
                                    fontSize = 9.5.sp
                                )
                            )
                        }

                        when {
                            hasValidLitersError -> {
                                Text(
                                    text = "Corrija a quantidade de litros acima para calcular a autonomia estimada.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFF8A80), fontSize = 11.sp)
                                )
                            }
                            item.estimatedAutonomyKm == null -> {
                                Text(
                                    text = "Informe acima quantos litros deseja simular para ver a quilometragem estimada.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }
                            else -> {
                                Text(
                                    text = "~${Formatters.formatNumber(item.estimatedAutonomyKm, 0)} km",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        color = NeonCyan
                                    ),
                                    modifier = Modifier.testTag("txt_est_autonomy_$slug")
                                )
                                if (item.isHighVariation && item.estimatedRangeMinKm != null && item.estimatedRangeMaxKm != null) {
                                    Text(
                                        text = "Faixa provável (alta variação): ${Formatters.formatNumber(item.estimatedRangeMinKm, 0)} km a ${Formatters.formatNumber(item.estimatedRangeMaxKm, 0)} km",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFFFD180)
                                        ),
                                        modifier = Modifier.testTag("txt_est_range_$slug")
                                    )
                                }
                            }
                        }
                    }
                }

                if (!hasValidLitersError &&
                    item.estimatedAutonomyKm != null &&
                    item.isHighVariation &&
                    item.estimatedRangeMinKm != null &&
                    item.estimatedRangeMaxKm != null
                ) {
                    AutonomyRangeBar(
                        minVal = item.estimatedRangeMinKm,
                        midVal = item.estimatedAutonomyKm,
                        maxVal = item.estimatedRangeMaxKm
                    )
                }

                // Bloco 3: Combustível e Custo Estimados para Distância Desejada
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = IndustrialOrange,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Route,
                                contentDescription = null,
                                tint = IndustrialOrange,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "TRAJETO DESEJADO (${item.inputDistanceKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "informe km"})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TextMuted,
                                    fontSize = 9.5.sp
                                )
                            )
                        }

                        when {
                            hasValidDistanceError -> {
                                Text(
                                    text = "Corrija a distância desejada acima para estimar litros e custo.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFFF8A80), fontSize = 11.sp)
                                )
                            }
                            item.estimatedLitersNeeded == null -> {
                                Text(
                                    text = "Informe uma distância desejada para estimar combustível necessário e custo.",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                                )
                            }
                            else -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Combustível est.: ~${Formatters.formatLiters(item.estimatedLitersNeeded)}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary,
                                            fontSize = 12.5.sp
                                        ),
                                        modifier = Modifier.testTag("txt_est_liters_$slug")
                                    )
                                    val costText = item.estimatedCostForDistance?.let {
                                        "Custo est.: ${Formatters.formatCurrency(it)}"
                                    } ?: "Custo indisponível"
                                    Text(
                                        text = costText,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Black,
                                            color = if (item.estimatedCostForDistance != null) IndustrialOrange else TextMuted,
                                            fontSize = 12.5.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.testTag("txt_est_cost_$slug")
                                    )
                                }

                                if (item.isHighVariation && item.estimatedLitersMin != null && item.estimatedLitersMax != null) {
                                    Text(
                                        text = "Variação estimada de volume: ${Formatters.formatLiters(item.estimatedLitersMin)} a ${Formatters.formatLiters(item.estimatedLitersMax)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFFFD180))
                                    )
                                }

                                val priceNote = if (item.referencePricePerLiter != null) {
                                    "Preço de referência: ${Formatters.formatCurrency(item.referencePricePerLiter)}/L (média de ${item.priceSampleCount} abast. em ${item.pricePeriodLabel})"
                                } else {
                                    "Sem preço recente válido registrado para ${item.fuelName} neste período — custo não estimado."
                                }
                                Text(
                                    text = priceNote,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary),
                                    modifier = Modifier.testTag("txt_price_ref_$slug")
                                )
                            }
                        }
                    }
                }
            }

            // Bloco 4: Explicação transparente da confiabilidade
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = confColor,
                hasAccentSeam = false,
                contentPadding = PaddingValues(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val cvLabel = item.variationCoefficientPercent?.let { "CV ${Formatters.formatNumber(it, 1)}%" }
                    val deltaLabel = item.recentVsHistoricalDeltaPercent?.let { "Desvio recente ${Formatters.formatSignedPercent(it)}" }
                    val statsHeader = listOfNotNull("Critério de confiabilidade", cvLabel, deltaLabel).joinToString(" • ")
                    Text(
                        text = statsHeader,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = confColor,
                            fontSize = 9.5.sp
                        )
                    )
                    item.confidenceReasons.forEach { reason ->
                        Text(
                            text = "• $reason",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = Color(0xFFB5C4D4))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AutonomyRangeBar(
    minVal: Double,
    midVal: Double,
    maxVal: Double
) {
    val span = (maxVal - minVal).coerceAtLeast(1e-6)
    val midFraction = ((midVal - minVal) / span).toFloat().coerceIn(0f, 1f)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .padding(vertical = 2.dp)
    ) {
        val h = size.height
        val w = size.width
        val trackTop = h * 0.22f
        val trackH = h * 0.56f
        val corner = CornerRadius(trackH / 2f, trackH / 2f)

        // Canaleta metálica rebaixada
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF0A0E14), Color(0xFF1A2432), Color(0xFF233042))),
            topLeft = Offset(0f, trackTop),
            size = Size(w, trackH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color(0x55758AA4),
            topLeft = Offset(0f, trackTop),
            size = Size(w, trackH),
            cornerRadius = corner,
            style = Stroke(width = 1f)
        )

        // Faixa cilíndrica 3D do intervalo estimado
        val rangeLeft = w * 0.1f
        val rangeW = w * 0.8f
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.5f),
            topLeft = Offset(rangeLeft, trackTop + 1.5f),
            size = Size(rangeW, trackH),
            cornerRadius = corner
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFFB057), IndustrialOrange, Color(0xFF8C3700)),
                startY = trackTop,
                endY = trackTop + trackH
            ),
            topLeft = Offset(rangeLeft, trackTop),
            size = Size(rangeW, trackH),
            cornerRadius = corner
        )
        drawLine(
            color = Color.White.copy(alpha = 0.55f),
            start = Offset(rangeLeft + trackH * 0.4f, trackTop + trackH * 0.25f),
            end = Offset(rangeLeft + rangeW - trackH * 0.4f, trackTop + trackH * 0.25f),
            strokeWidth = 1.2f,
            cap = StrokeCap.Round
        )

        // Marcador esférico 3D ciano no valor médio
        val markerX = rangeLeft + (rangeW * midFraction)
        draw3DSphericalNode(
            center = Offset(markerX, h / 2f),
            accentColor = NeonCyan,
            radius = h * 0.40f,
            isHighlighted = true
        )
    }
}
