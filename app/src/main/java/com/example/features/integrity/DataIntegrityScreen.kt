package com.example.features.integrity

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.domain.model.DataIntegrityReport
import com.example.domain.model.IntegrityCategory
import com.example.domain.model.IntegrityCategorySummary
import com.example.domain.model.IntegrityFinding
import com.example.domain.model.IntegrityStatus
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint

@Composable
fun DataIntegrityScreen(
    uiState: DataIntegrityUiState,
    onSelectCategoryFilter: (IntegrityCategory?) -> Unit,
    onSelectStatusFilter: (IntegrityStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenFindingDetail: (IntegrityFinding) -> Unit,
    onDismissFindingDetail: () -> Unit,
    onRefreshAudit: () -> Unit,
    onNavigateToModule: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)
    val fuelTheme = LocalFuelVisualTheme.current

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("data_integrity_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AutovexMetallicPanel(
                cutCornerSize = 0.dp,
                hasOrangeBottomGlow = true,
                hasRivets = false,
                testTag = "data_integrity_header"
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
                        testTag = "btn_back_integrity"
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CENTRAL DE INTEGRIDADE DOS DADOS",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 15.sp,
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Diagnóstico somente leitura • Nenhuma alteração automática",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Reverificar integridade",
                        onClick = onRefreshAudit,
                        tint = TextPrimary,
                        accentColor = fuelTheme.highlight,
                        size = 42.dp,
                        testTag = "btn_refresh_integrity"
                    )
                }
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "AUDITANDO INTEGRIDADE",
                    subtitle = "Verificando consistência local dos registros...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val report = uiState.report
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp)
                        .testTag("data_integrity_scroll"),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        IntegritySummaryCard(report = report)
                    }

                    item {
                        ReadOnlyGuaranteeBanner()
                    }

                    item {
                        Text(
                            text = "VERIFICAÇÕES POR CATEGORIA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                                letterSpacing = 0.9.sp
                            )
                        )
                    }

                    items(
                        items = report.categorySummaries,
                        key = { it.category.name }
                    ) { summary ->
                        IntegrityCategoryCard(
                            summary = summary,
                            isSelected = uiState.selectedCategoryFilter == summary.category,
                            onClick = { onSelectCategoryFilter(summary.category) }
                        )
                    }

                    item {
                        IntegrityFilterSection(
                            selectedCategory = uiState.selectedCategoryFilter,
                            selectedStatus = uiState.selectedStatusFilter,
                            onSelectCategory = onSelectCategoryFilter,
                            onSelectStatus = onSelectStatusFilter,
                            onClearFilters = onClearFilters
                        )
                    }

                    item {
                        Text(
                            text = "OCORRÊNCIAS E AUDITORIA (${uiState.filteredFindings.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                                letterSpacing = 0.9.sp
                            )
                        )
                    }

                    if (uiState.filteredFindings.isEmpty()) {
                        item {
                            EmptyIntegrityFindingsCard(
                                hasActiveFilters = uiState.selectedCategoryFilter != null ||
                                    uiState.selectedStatusFilter != null,
                                overallStatus = report.overallStatus,
                                onClearFilters = onClearFilters
                            )
                        }
                    } else {
                        items(
                            items = uiState.filteredFindings,
                            key = { it.id }
                        ) { finding ->
                            IntegrityFindingCard(
                                finding = finding,
                                onClick = { onOpenFindingDetail(finding) }
                            )
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }

        uiState.selectedFindingForDetail?.let { finding ->
            IntegrityFindingDetailDialog(
                finding = finding,
                onDismiss = onDismissFindingDetail,
                onNavigateToModule = { route ->
                    onDismissFindingDetail()
                    onNavigateToModule(route)
                }
            )
        }
    }
}

@Composable
private fun IntegritySummaryCard(report: DataIntegrityReport) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (statusColor, statusIcon) = statusVisuals(report.overallStatus)

    AutovexMetallicCard(
        modifier = Modifier.fillMaxWidth(),
        glowAccent = statusColor,
        testTag = "data_integrity_summary_card"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        imageVector = statusIcon,
                        contentDescription = report.overallStatus.label,
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "SITUAÇÃO GERAL DA BASE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = TextMuted,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = report.overallStatus.label.uppercase(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.testTag("data_integrity_overall_status")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = Formatters.formatShortDate(report.evaluatedAtMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            color = TextPrimary,
                            fontSize = 10.sp
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IntegrityStatCell(
                    label = "Verificações",
                    value = report.totalChecksCount.toString(),
                    color = fuelTheme.primary,
                    testTag = "integrity_count_total",
                    modifier = Modifier.weight(1f)
                )
                IntegrityStatCell(
                    label = "Sem falhas",
                    value = report.cleanRecordsCount.toString(),
                    color = StatusGreen,
                    testTag = "integrity_count_clean",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IntegrityStatCell(
                    label = "Alertas atenção",
                    value = report.attentionCount.toString(),
                    color = StatusAmber,
                    testTag = "integrity_count_attention",
                    modifier = Modifier.weight(1f)
                )
                IntegrityStatCell(
                    label = "Necessita revisão",
                    value = report.needsReviewCount.toString(),
                    color = StatusRed,
                    testTag = "integrity_count_review",
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Ciclos completos: ${report.completedCyclesCount} (${report.mixedCyclesCount} misto(s)) • Pedágios reembolsáveis isolados: ${report.reimbursableTollsCount}",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextSecondary,
                    fontSize = 10.5.sp
                )
            )
        }
    }
}

@Composable
private fun IntegrityStatCell(
    label: String,
    value: String,
    color: Color,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val valueFontSize = if (value.length >= 10) 14.sp else 18.sp
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = color,
        hasAccentSeam = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        testTag = testTag,
        modifier = modifier
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = TextSecondary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReadOnlyGuaranteeBanner() {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = fuelTheme.primary,
        hasAccentSeam = true,
        contentPadding = PaddingValues(12.dp),
        testTag = "integrity_readonly_banner",
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = "Proteção de dados",
                tint = TextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = "Auditoria passiva e segura: nenhum lançamento, ciclo, odômetro, despesa ou backup é alterado ou excluído automaticamente.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            )
        }
    }
}

@Composable
private fun IntegrityCategoryCard(
    summary: IntegrityCategorySummary,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (statusColor, _) = statusVisuals(summary.status)
    val catIcon = categoryIcon(summary.category)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .opticalLiquidGlassSurface(
                cornerRadius = 16.dp,
                accentColor = if (isSelected) fuelTheme.primary else statusColor
            )
            .clickable(onClick = onClick)
            .testTag("integrity_category_${summary.category.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.22f))
                    .border(1.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = catIcon,
                    contentDescription = summary.category.label,
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = summary.category.label.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = summary.status.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = summary.summaryMessage,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun IntegrityFilterSection(
    selectedCategory: IntegrityCategory?,
    selectedStatus: IntegrityStatus?,
    onSelectCategory: (IntegrityCategory?) -> Unit,
    onSelectStatus: (IntegrityStatus?) -> Unit,
    onClearFilters: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "integrity_filters_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FILTROS DE AUDITORIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary
                    )
                )
                if (selectedCategory != null || selectedStatus != null) {
                    AutovexGlassActionButton(
                        text = "LIMPAR",
                        onClick = onClearFilters,
                        accentColor = fuelTheme.primary,
                        minHeight = 36.dp,
                        testTag = "btn_clear_integrity_filters"
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    IntegrityChip(
                        label = "Todos os status",
                        isSelected = selectedStatus == null,
                        accentColor = fuelTheme.primary,
                        onClick = { onSelectStatus(null) }
                    )
                }
                items(IntegrityStatus.entries) { status ->
                    val (color, _) = statusVisuals(status)
                    IntegrityChip(
                        label = status.label,
                        isSelected = selectedStatus == status,
                        accentColor = color,
                        onClick = { onSelectStatus(status) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    IntegrityChip(
                        label = "Todas categorias",
                        isSelected = selectedCategory == null,
                        accentColor = fuelTheme.primary,
                        onClick = { onSelectCategory(null) }
                    )
                }
                items(IntegrityCategory.entries) { cat ->
                    IntegrityChip(
                        label = cat.label,
                        isSelected = selectedCategory == cat,
                        accentColor = fuelTheme.primary,
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
        }
    }
}

@Composable
private fun IntegrityChip(
    label: String,
    isSelected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .opticalLiquidGlassChip(isSelected = isSelected, accentColor = accentColor, cornerRadius = 14.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) TextPrimary else TextSecondary
            )
        )
    }
}

@Composable
private fun IntegrityFindingCard(
    finding: IntegrityFinding,
    onClick: () -> Unit
) {
    val (statusColor, statusIcon) = statusVisuals(finding.status)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .opticalLiquidGlassSurface(cornerRadius = 16.dp, accentColor = statusColor)
            .clickable(onClick = onClick)
            .testTag("integrity_finding_${finding.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = finding.status.label,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = finding.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            fontSize = 10.sp
                        )
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = finding.status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            color = TextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = finding.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 13.5.sp
                )
            )

            Text(
                text = finding.explanation,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = finding.relatedRecordLabel ?: "Toque para orientação manual",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        color = TextPrimary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Ver detalhes",
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyIntegrityFindingsCard(
    hasActiveFilters: Boolean,
    overallStatus: IntegrityStatus,
    onClearFilters: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = if (overallStatus == IntegrityStatus.ALL_GOOD) StatusGreen else fuelTheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 16.dp, accentColor = accent)
            .testTag("integrity_empty_findings_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = TextPrimary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = if (hasActiveFilters) {
                    "Nenhuma ocorrência com os filtros selecionados"
                } else {
                    "Tudo certo — nenhuma inconsistência detectada"
                },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Text(
                text = if (hasActiveFilters) {
                    "Limpe os filtros para visualizar todas as verificações da base."
                } else {
                    "Os registros de combustível, ciclos, odômetro e financeiro estão consistentes entre si."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            )
            if (hasActiveFilters) {
                AutovexIndustrialButton(
                    text = "MOSTRAR TUDO",
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onClearFilters
                )
            }
        }
    }
}

@Composable
private fun IntegrityFindingDetailDialog(
    finding: IntegrityFinding,
    onDismiss: () -> Unit,
    onNavigateToModule: (String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (statusColor, statusIcon) = statusVisuals(finding.status)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = finding.status.label,
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = finding.status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    )
                    Text(
                        text = finding.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = finding.explanation,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TextPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                )

                if (finding.recordSnapshotLines.isNotEmpty()) {
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        accentColor = fuelTheme.primary,
                        hasAccentSeam = false,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "DADOS DO REGISTRO ANALISADO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 10.5.sp
                                )
                            )
                            finding.recordSnapshotLines.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }

                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = statusColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "ORIENTAÇÃO PARA REVISÃO MANUAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.5.sp
                            )
                        )
                        Text(
                            text = finding.guidance,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextPrimary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            val module = finding.targetModule
            if (module != null) {
                AutovexGlassActionButton(
                    text = "IR PARA ${module.label.uppercase()}",
                    onClick = { onNavigateToModule(module.route) },
                    accentColor = fuelTheme.primary,
                    isPrimary = true,
                    testTag = "btn_integrity_go_to_module"
                )
            }
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = TextSecondary,
                testTag = "btn_integrity_close_detail"
            )
        }
    )
}

private fun statusVisuals(status: IntegrityStatus): Pair<Color, ImageVector> = when (status) {
    IntegrityStatus.ALL_GOOD -> StatusGreen to Icons.Filled.CheckCircle
    IntegrityStatus.ATTENTION -> StatusAmber to Icons.Filled.Warning
    IntegrityStatus.NEEDS_REVIEW -> StatusRed to Icons.Filled.ErrorOutline
    IntegrityStatus.INSUFFICIENT_DATA -> SteelHighlight to Icons.Filled.Info
}

private fun categoryIcon(category: IntegrityCategory): ImageVector = when (category) {
    IntegrityCategory.FUEL -> Icons.Filled.LocalGasStation
    IntegrityCategory.CYCLES -> Icons.Filled.Autorenew
    IntegrityCategory.ODOMETER -> Icons.Filled.Speed
    IntegrityCategory.FINANCIAL -> Icons.Filled.MonetizationOn
}
