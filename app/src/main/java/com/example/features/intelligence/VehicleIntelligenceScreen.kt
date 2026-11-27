package com.example.features.intelligence

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.DiagnosticFinding
import com.example.domain.model.DiagnosticPeriodFilter
import com.example.domain.model.EvolutionCompareMode
import com.example.domain.model.EvolutionEventCategory
import com.example.domain.model.EvolutionHistoryFilter
import com.example.domain.model.HubInsightCategory
import com.example.domain.model.RealCostPeriodFilter
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun VehicleIntelligenceScreen(
    uiState: VehicleIntelligenceUiState,
    onSelectTab: (IntelligenceTab) -> Unit,
    onSelectHubPeriod: (DiagnosticPeriodFilter) -> Unit = {},
    onSelectHubFuel: (String) -> Unit = {},
    onSelectHubCategory: (HubInsightCategory?) -> Unit = {},
    onSelectDiagnosticFuel: (String) -> Unit,
    onSelectDiagnosticPeriod: (DiagnosticPeriodFilter) -> Unit = {},
    onSelectAutonomyFuel: (String) -> Unit = {},
    onSelectAutonomyPeriod: (DiagnosticPeriodFilter) -> Unit = {},
    onSimulationLitersChanged: (String) -> Unit = {},
    onTripDistanceChanged: (String) -> Unit,
    onSelectEvolutionCategory: (EvolutionEventCategory) -> Unit = {},
    onSelectEvolutionPeriod: (RealCostPeriodFilter) -> Unit = {},
    onSetEvolutionCustomRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectEvolutionFuel: (String) -> Unit = {},
    onSelectEvolutionCompareMode: (EvolutionCompareMode) -> Unit = {},
    onSelectEvolutionPeriodB: (RealCostPeriodFilter) -> Unit = {},
    onSetEvolutionCompareBRange: (Long, Long) -> Unit = { _, _ -> },
    onSelectEvolutionHistoryFilter: (EvolutionHistoryFilter) -> Unit = {},
    onNavigateToAlerts: () -> Unit = {},
    onNavigateToSmartTimeline: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val fuelTheme = LocalFuelVisualTheme.current
    var selectedFindingForDetail by remember { mutableStateOf<DiagnosticFinding?>(null) }
    var activeDateTarget by remember { mutableStateOf<EvolutionDateTarget?>(null) }

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("intelligence_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AutovexMetallicPanel(
                cutCornerSize = 0.dp,
                hasOrangeBottomGlow = true,
                hasRivets = false,
                testTag = "intelligence_header_panel"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutovexGlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar",
                        onClick = onNavigateBack,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 42.dp,
                        testTag = "btn_back_intelligence"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "INTELIGÊNCIA VEICULAR",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Diagnóstico estatístico, autonomia & evolução offline",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            )
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Analytics,
                        contentDescription = "Inteligência",
                        tint = TextPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "ANALISANDO TELEMETRIA",
                    subtitle = "Cruzando séries reais do veículo...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IntelligenceTab.entries.forEach { tab ->
                        val selected = uiState.selectedTab == tab
                        AutovexRaisedButton(
                            onClick = { onSelectTab(tab) },
                            isSelected = selected,
                            accentColor = fuelTheme.primary,
                            cutCornerSize = 6.dp,
                            extrudeX = 3.dp,
                            extrudeY = 4.dp,
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            testTag = tab.testTag
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) TextPrimary else TextSecondary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .testTag("intelligence_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(2.dp)) }

                    when (uiState.selectedTab) {
                        IntelligenceTab.CENTRAL -> intelligenceHubTabItems(
                            uiState = uiState,
                            onSelectHubPeriod = onSelectHubPeriod,
                            onSelectHubFuel = onSelectHubFuel,
                            onSelectHubCategory = onSelectHubCategory
                        )
                        IntelligenceTab.DIAGNOSTICO -> diagnosticTabItems(
                            uiState = uiState,
                            onSelectDiagnosticFuel = onSelectDiagnosticFuel,
                            onSelectDiagnosticPeriod = onSelectDiagnosticPeriod,
                            onSelectFindingDetail = { finding -> selectedFindingForDetail = finding },
                            onNavigateToAlerts = onNavigateToAlerts
                        )
                        IntelligenceTab.AUTONOMIA -> autonomySimulationTabItems(
                            uiState = uiState,
                            onSelectAutonomyFuel = onSelectAutonomyFuel,
                            onSelectAutonomyPeriod = onSelectAutonomyPeriod,
                            onSimulationLitersChanged = onSimulationLitersChanged,
                            onTripDistanceChanged = onTripDistanceChanged
                        )
                        IntelligenceTab.EVOLUCAO -> evolutionHistoryTabItems(
                            uiState = uiState,
                            onSelectEvolutionPeriod = onSelectEvolutionPeriod,
                            onPickEvolutionDate = { target -> activeDateTarget = target },
                            onSelectEvolutionFuel = onSelectEvolutionFuel,
                            onSelectEvolutionCompareMode = onSelectEvolutionCompareMode,
                            onSelectEvolutionPeriodB = onSelectEvolutionPeriodB,
                            onSelectEvolutionHistoryFilter = onSelectEvolutionHistoryFilter,
                            onOpenFullTimeline = onNavigateToSmartTimeline
                        )
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }

    selectedFindingForDetail?.let { finding ->
        DiagnosticFindingDetailDialog(
            finding = finding,
            onDismiss = { selectedFindingForDetail = null }
        )
    }

    activeDateTarget?.let { target ->
        val initialMs = when (target) {
            EvolutionDateTarget.PERIOD_A_START -> uiState.evolutionCustomStartMs
            EvolutionDateTarget.PERIOD_A_END -> uiState.evolutionCustomEndMs
            EvolutionDateTarget.PERIOD_B_START -> uiState.evolutionCompareBStartMs
            EvolutionDateTarget.PERIOD_B_END -> uiState.evolutionCompareBEndMs
        }
        AutovexDatePickerDialog(
            initialTimestampMs = initialMs,
            onDismiss = { activeDateTarget = null },
            onDateSelected = { pickedMs ->
                when (target) {
                    EvolutionDateTarget.PERIOD_A_START ->
                        onSetEvolutionCustomRange(pickedMs, uiState.evolutionCustomEndMs)
                    EvolutionDateTarget.PERIOD_A_END ->
                        onSetEvolutionCustomRange(uiState.evolutionCustomStartMs, pickedMs)
                    EvolutionDateTarget.PERIOD_B_START ->
                        onSetEvolutionCompareBRange(pickedMs, uiState.evolutionCompareBEndMs)
                    EvolutionDateTarget.PERIOD_B_END ->
                        onSetEvolutionCompareBRange(uiState.evolutionCompareBStartMs, pickedMs)
                }
                activeDateTarget = null
            }
        )
    }
}
