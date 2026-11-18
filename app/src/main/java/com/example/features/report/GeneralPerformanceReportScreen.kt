package com.example.features.report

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Speed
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
import com.example.core.util.Formatters
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.ChartsUiSectionTagHelper
import com.example.domain.model.GeneralReportComparisonMode
import com.example.domain.model.GeneralReportPeriod
import com.example.features.charts.FilterChipButton
import com.example.features.charts.SummaryBadgeCard
import com.example.features.performance.VehicleEfficiencySection
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.theme.IndustrialOrange
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

private enum class ReportDateTarget {
    A_START,
    A_END,
    B_START,
    B_END
}

@Composable
fun GeneralPerformanceReportScreen(
    uiState: GeneralPerformanceReportUiState,
    onSelectPeriod: (GeneralReportPeriod) -> Unit,
    onSetCustomARange: (Long, Long) -> Unit,
    onSelectFuelFilter: (String) -> Unit,
    onSelectComparisonMode: (GeneralReportComparisonMode) -> Unit,
    onSelectPeriodB: (GeneralReportPeriod) -> Unit,
    onSetCustomBRange: (Long, Long) -> Unit,
    onNavigateToModule: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    var activeDateTarget by remember { mutableStateOf<ReportDateTarget?>(null) }

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("general_report_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AutovexMetallicPanel(
                cutCornerSize = 0.dp,
                hasOrangeBottomGlow = true,
                hasRivets = false,
                testTag = "general_report_header_panel"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("btn_back_general_report")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = IndustrialOrange
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RELATÓRIO GERAL DE DESEMPENHO",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.report.executive.vehicleLabel + " • Consolidado Offline",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                color = NeonCyan
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.Filled.Assessment,
                        contentDescription = "Relatório Geral",
                        tint = IndustrialOrange,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "GERANDO RELATÓRIO GERAL",
                    subtitle = "Consolidando indicadores e períodos...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val report = uiState.report
                val fuelChoices = listOf(ChartsAdvancedAnalytics.FILTER_ALL) + report.fuelSection.availableFuels

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                        .testTag("general_report_scroll_container"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Controles de período e combustível
                    item(key = "rep_filters") {
                        Spacer(modifier = Modifier.height(2.dp))
                        AutovexMetallicPanel(
                            cutCornerSize = 10.dp,
                            hasOrangeBottomGlow = false,
                            testTag = "general_report_filter_bar"
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "PERÍODO ANALISADO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = IndustrialOrange,
                                        fontSize = 10.sp
                                    )
                                )
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(GeneralReportPeriod.entries) { period ->
                                        FilterChipButton(
                                            label = period.label,
                                            isSelected = uiState.selectedPeriod == period,
                                            accentColor = IndustrialOrange,
                                            testTag = "report_period_${period.name.lowercase()}",
                                            onClick = { onSelectPeriod(period) }
                                        )
                                    }
                                }

                                if (uiState.selectedPeriod == GeneralReportPeriod.CUSTOM) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ReportDateButton(
                                            label = "Início",
                                            dateText = Formatters.formatShortDate(uiState.customAStartMs),
                                            onClick = { activeDateTarget = ReportDateTarget.A_START },
                                            modifier = Modifier.weight(1f).testTag("btn_report_a_start")
                                        )
                                        ReportDateButton(
                                            label = "Fim",
                                            dateText = Formatters.formatShortDate(uiState.customAEndMs),
                                            onClick = { activeDateTarget = ReportDateTarget.A_END },
                                            modifier = Modifier.weight(1f).testTag("btn_report_a_end")
                                        )
                                    }
                                }

                                if (report.fuelSection.availableFuels.isNotEmpty()) {
                                    Text(
                                        text = "FILTRO DE COMBUSTÍVEL (SEPARAÇÃO ISOLADA)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            color = TextMuted,
                                            fontSize = 9.5.sp
                                        )
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(fuelChoices) { fuel ->
                                            val isAll = ChartsAdvancedAnalytics.isAllFilter(fuel)
                                            val selected = if (isAll) {
                                                ChartsAdvancedAnalytics.isAllFilter(uiState.selectedFuelFilter)
                                            } else {
                                                ChartsAdvancedAnalytics.fuelKey(fuel) == ChartsAdvancedAnalytics.fuelKey(uiState.selectedFuelFilter)
                                            }
                                            FilterChipButton(
                                                label = if (isAll) "Todos" else fuel,
                                                isSelected = selected,
                                                accentColor = NeonCyan,
                                                testTag = "report_fuel_${ChartsUiSectionTagHelper.slug(fuel)}",
                                                onClick = { onSelectFuelFilter(fuel) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Resumo Executivo
                    item(key = "rep_executive") {
                        val exec = report.executive
                        AutovexMetallicPanel(
                            cutCornerSize = 10.dp,
                            hasOrangeBottomGlow = true,
                            testTag = "report_executive_section"
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReportSectionHeader(
                                    title = "1. RESUMO EXECUTIVO",
                                    subtitle = exec.periodLabel,
                                    icon = Icons.Filled.Speed,
                                    accent = NeonCyan
                                )

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SummaryBadgeCard(
                                        label = "DISTÂNCIA RASTREADA",
                                        value = exec.trackedDistanceKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Indisponível",
                                        accent = if (exec.trackedDistanceKm != null) NeonCyan else StatusAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryBadgeCard(
                                        label = "CUSTO OPER. PAGO",
                                        value = Formatters.formatCurrency(exec.operationalTotalPaid),
                                        accent = IndustrialOrange,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    SummaryBadgeCard(
                                        label = "CUSTO REAL / KM",
                                        value = exec.operationalCostPerKm?.let { "R$ ${Formatters.formatNumber(it, 2)}/km" } ?: "Indisponível",
                                        accent = if (exec.operationalCostPerKm != null) StatusGreen else StatusAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SummaryBadgeCard(
                                        label = "PEDÁGIOS (SEPARADO)",
                                        value = Formatters.formatCurrency(exec.tollsTotalAmount),
                                        accent = StatusAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                AutovexInsetField(
                                    modifier = Modifier.fillMaxWidth(),
                                    cutCornerSize = 6.dp,
                                    accentColor = NeonCyan,
                                    hasAccentSeam = false,
                                    contentPadding = PaddingValues(8.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(
                                                text = "Abast.: ${exec.fuelEntriesCount} • Ciclos puros: ${exec.completedCyclesCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                                            )
                                            Text(
                                                text = "Manut. concl.: ${exec.completedMaintenanceCount} • Pedágios: ${exec.tollsCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                                            )
                                        }

                                        if (exec.startOdometerKm != null && exec.endOdometerKm != null) {
                                            Text(
                                                text = "Odômetro no recorte: ${Formatters.formatNumber(exec.startOdometerKm, 0)} → ${Formatters.formatNumber(exec.endOdometerKm, 0)} km",
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = NeonCyan)
                                            )
                                        } else if (exec.distanceUnavailableReason != null) {
                                            Text(
                                                text = exec.distanceUnavailableReason,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = StatusAmber)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Síntese Executiva Offline
                    item(key = "rep_insights") {
                        ReportInsightsPanel(insights = report.insights)
                    }

                    // 2. Combustível e Consumo
                    item(key = "rep_fuel") {
                        ReportFuelConsumptionSectionCard(
                            section = report.fuelSection,
                            onOpenFuelModule = { onNavigateToModule("abastecer") }
                        )
                    }

                    // 3. Financeiro e Custo Real
                    item(key = "rep_financial") {
                        ReportFinancialSectionCard(
                            section = report.financialSection,
                            onOpenFinancialModule = { onNavigateToModule("financeiro") }
                        )
                    }

                    // 4. Manutenção
                    item(key = "rep_maintenance") {
                        ReportMaintenanceSectionCard(
                            section = report.maintenanceSection,
                            onOpenMaintenanceModule = { onNavigateToModule("manutencao") }
                        )
                    }

                    // 5. Índice de Eficiência Oficial (Prompt 1 reutilizado integralmente)
                    item(key = "rep_efficiency") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            VehicleEfficiencySection(
                                efficiencyReport = report.efficiencySection.efficiencyReport,
                                onNavigateToDiagnostic = { onNavigateToModule("inteligencia") }
                            )
                            if (report.efficiencySection.usesGlobalBaselineNote) {
                                Text(
                                    text = "Nota: Para recortes personalizados ou 12 meses, o Índice de Eficiência oficial utiliza a linha de base consolidada do histórico (${report.efficiencySection.mappedDiagnosticPeriodLabel}).",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextMuted),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }

                    // 6. Pedágios e Reembolsos
                    item(key = "rep_tolls") {
                        ReportTollSectionCard(
                            section = report.tollSection,
                            onOpenTollsModule = { onNavigateToModule("gestao_pedagios") }
                        )
                    }

                    // 7. Comparação entre Períodos
                    item(key = "rep_comparison") {
                        ReportComparisonSectionCard(
                            compareMode = uiState.compareMode,
                            periodB = uiState.selectedPeriodB,
                            customBStartMs = uiState.customBStartMs,
                            customBEndMs = uiState.customBEndMs,
                            comparison = report.comparison,
                            onSelectCompareMode = onSelectComparisonMode,
                            onSelectPeriodB = onSelectPeriodB,
                            onPickBStart = { activeDateTarget = ReportDateTarget.B_START },
                            onPickBEnd = { activeDateTarget = ReportDateTarget.B_END }
                        )
                    }

                    item(key = "rep_bottom_spacer") {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }
    }

    activeDateTarget?.let { target ->
        val initialMs = when (target) {
            ReportDateTarget.A_START -> uiState.customAStartMs
            ReportDateTarget.A_END -> uiState.customAEndMs
            ReportDateTarget.B_START -> uiState.customBStartMs
            ReportDateTarget.B_END -> uiState.customBEndMs
        }
        AutovexDatePickerDialog(
            initialTimestampMs = initialMs,
            onDismiss = { activeDateTarget = null },
            onDateSelected = { pickedMs ->
                when (target) {
                    ReportDateTarget.A_START -> onSetCustomARange(pickedMs, uiState.customAEndMs)
                    ReportDateTarget.A_END -> onSetCustomARange(uiState.customAStartMs, pickedMs)
                    ReportDateTarget.B_START -> onSetCustomBRange(pickedMs, uiState.customBEndMs)
                    ReportDateTarget.B_END -> onSetCustomBRange(uiState.customBStartMs, pickedMs)
                }
                activeDateTarget = null
            }
        )
    }
}

@Composable
private fun ReportDateButton(
    label: String,
    dateText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        modifier = modifier,
        accentColor = NeonCyan,
        cutCornerSize = 6.dp,
        extrudeX = 3.dp,
        extrudeY = 4.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = TextMuted))
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = NeonCyan
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Icon(Icons.Filled.CalendarToday, contentDescription = label, tint = IndustrialOrange, modifier = Modifier.size(16.dp))
        }
    }
}
