package com.example.features.tolls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TollReimbursementHistoryEntity
import com.example.domain.model.TollAuditOverview
import com.example.domain.model.TollDuplicatePdfPrompt
import com.example.domain.model.TollMonthlyComparisonRow
import com.example.domain.model.TollPassageOriginInfo
import com.example.domain.model.TollReportAuditSummary
import com.example.domain.model.TollReportReimbursementStatus
import com.example.domain.model.TollSmartReimbursementDashboard
import com.example.domain.model.TollTwoMonthsComparison
import com.example.domain.model.TollWeeklySummary
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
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
import com.example.ui.components.blendDarkCrystalTint
import kotlin.math.abs

@Composable
internal fun TollSmartReimbursementDashboardPanel(
    dashboard: TollSmartReimbursementDashboard,
    hasActiveFilters: Boolean
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val animatedProgress by animateFloatAsState(
        targetValue = (dashboard.reimbursedPercentByValue / 100.0).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "smart_reimb_progress"
    )

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        testTag = "toll_smart_reimbursement_dashboard"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        Icons.Filled.AccountBalanceWallet,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "PAINEL INTELIGENTE DE REEMBOLSOS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = if (hasActiveFilters) {
                                "Atualizado em tempo real pelo filtro ativo"
                            } else {
                                "Visão consolidada • Ponderado pelo valor (R$)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }
                Surface(
                    color = StatusGreen.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, StatusGreen.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "${Formatters.formatNumber(dashboard.reimbursedPercentByValue, 1)}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = OxaniumFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        ),
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("txt_smart_reimbursed_percent")
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.65f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(fuelTheme.primary, StatusGreen)))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TollKpiBox(
                    label = "Total Pago",
                    value = Formatters.formatCurrency(dashboard.paidTotalAmount),
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TollKpiBox(
                    label = "Reembolsado",
                    value = Formatters.formatCurrency(dashboard.reimbursedTotalAmount),
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
                TollKpiBox(
                    label = "Pendente",
                    value = Formatters.formatCurrency(dashboard.pendingReimbursementAmount),
                    accent = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            AutovexInsetField(
                cutCornerSize = 0.dp,
                cornerRadius = 8.dp,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Passagens: ${dashboard.passagesCount} (${dashboard.reimbursedCount}/${dashboard.reimbursableCount} reembolsadas)",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                        )
                        Text(
                            text = "Relatórios: ${dashboard.totalReportsCount}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReportCountPill(
                            label = "Totalmente: ${dashboard.fullyReimbursedReportsCount}",
                            color = StatusGreen,
                            modifier = Modifier.weight(1f)
                        )
                        ReportCountPill(
                            label = "Parcial: ${dashboard.partiallyReimbursedReportsCount}",
                            color = fuelTheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        ReportCountPill(
                            label = "Aguardando: ${dashboard.awaitingReimbursementReportsCount}",
                            color = StatusAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportCountPill(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = color.copy(alpha = 0.20f),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun TollBatchAuditBanner(
    audit: TollReportAuditSummary
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = when {
        audit.hasAnyInconsistency -> StatusAmber
        audit.reconciliationAvailable && audit.matchesPdfTotal -> StatusGreen
        else -> fuelTheme.primary
    }
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp),
        testTag = "toll_batch_audit_banner",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (audit.hasAnyInconsistency) Icons.Filled.Warning else Icons.Filled.FactCheck,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "CONFERÊNCIA FINANCEIRA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary,
                            fontSize = 10.sp
                        )
                    )
                }
                Text(
                    text = when {
                        !audit.reconciliationAvailable && !audit.hasAnyInconsistency -> "SEM TOTAL NO PDF"
                        audit.hasAnyInconsistency -> "ATENÇÃO"
                        else -> "CONFERIDO OK"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 9.5.sp
                    )
                )
            }

            if (audit.reconciliationAvailable) {
                val pdfTotal = audit.reportedTotalAmount ?: 0.0
                Text(
                    text = "PDF: ${Formatters.formatCurrency(pdfTotal)} • Soma: ${Formatters.formatCurrency(audit.calculatedTotalAmount)} • Dif.: ${Formatters.formatCurrency(audit.differenceAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
            } else {
                Text(
                    text = "Conferência documental não disponível (este PDF não possui total geral identificável). Soma calculada: ${Formatters.formatCurrency(audit.calculatedTotalAmount)}",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                )
            }

            audit.inconsistencyReasons.forEach { reason ->
                Text(
                    text = "• $reason",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.8.sp)
                )
            }
        }
    }
}

@Composable
internal fun TollAuditOverviewPanel(
    overview: TollAuditOverview,
    onSelectBatch: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(overview.reportsWithIssuesCount > 0) }
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "toll_audit_overview_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = if (overview.reportsWithIssuesCount > 0) Icons.Filled.Warning else Icons.Filled.FactCheck,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "AUDITORIA E CONFERÊNCIA DE RELATÓRIOS",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "${overview.reportsMatchedCount} OK • ${overview.reportsWithIssuesCount} com inconsistência • ${overview.reportsUnavailableCount} sem total",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                        )
                    }
                }
                Text(
                    text = if (expanded) "OCULTAR" else "VER",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (overview.reportAudits.isEmpty()) {
                        Text(
                            text = "Nenhum relatório importado para conferência.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                        )
                    } else {
                        overview.reportAudits.forEach { audit ->
                            val rowColor = when {
                                audit.hasAnyInconsistency -> StatusAmber
                                audit.reconciliationAvailable && audit.matchesPdfTotal -> StatusGreen
                                else -> TextSecondary
                            }
                            AutovexInsetField(
                                cutCornerSize = 0.dp,
                                cornerRadius = 8.dp,
                                accentColor = rowColor,
                                hasAccentSeam = true,
                                contentPadding = PaddingValues(9.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectBatch(audit.batchId) }
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${audit.batchCode} • ${audit.sourceFileName}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (audit.reconciliationAvailable) {
                                                if (audit.matchesPdfTotal) "OK" else "DIF ${Formatters.formatCurrency(abs(audit.differenceAmount))}"
                                            } else {
                                                "N/D"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = OrbitronFontFamily,
                                                fontFeatureSettings = "tnum",
                                                fontWeight = FontWeight.Black,
                                                color = TextPrimary,
                                                fontSize = 10.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Text(
                                        text = if (audit.reconciliationAvailable) {
                                            "PDF: ${Formatters.formatCurrency(audit.reportedTotalAmount ?: 0.0)} vs Soma: ${Formatters.formatCurrency(audit.calculatedTotalAmount)}"
                                        } else {
                                            "Conferência documental não disponível • Soma: ${Formatters.formatCurrency(audit.calculatedTotalAmount)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp)
                                    )
                                    audit.inconsistencyReasons.forEach { reason ->
                                        Text(
                                            text = "• $reason",
                                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TollMonthlyComparisonPanel(
    rows: List<TollMonthlyComparisonRow>,
    twoMonthsComparison: TollTwoMonthsComparison?,
    onSelectCompareMonths: (String?, String?) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "toll_monthly_comparison_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "COMPARATIVO MENSAL DE PEDÁGIOS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Agrupado pela data real da passagem • Reembolsado vs Pendente",
                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                    )
                }
            }

            if (rows.isEmpty()) {
                Text(
                    text = "Sem passagens registradas neste recorte para comparativo mensal.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                val maxSpent = rows.maxOf { it.spentAmount }.coerceAtLeast(1.0)
                rows.reversed().forEach { row ->
                    val reimbursedFrac = (row.reimbursedAmount / maxSpent).toFloat().coerceIn(0f, 1f)
                    val pendingFrac = (row.pendingAmount / maxSpent).toFloat().coerceIn(0f, 1f)
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        contentPadding = PaddingValues(10.dp),
                        testTag = "monthly_row_${row.monthKey}",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${row.monthLabel} (${row.passageCount} pass.)",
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
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatCurrency(row.spentAmount),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = OrbitronFontFamily,
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.Black,
                                        color = TextPrimary
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.65f))
                            ) {
                                if (reimbursedFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(reimbursedFrac)
                                            .fillMaxHeight()
                                            .background(StatusGreen)
                                    )
                                }
                                if (pendingFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((pendingFrac / (1f - reimbursedFrac).coerceAtLeast(0.01f)).coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .background(StatusAmber)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Reemb.: ${Formatters.formatCurrency(row.reimbursedAmount)} (${Formatters.formatNumber(row.reimbursedPercentByValue, 1)}%)",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "Pendente: ${Formatters.formatCurrency(row.pendingAmount)}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            row.previousMonthDeltaAmount?.let { delta ->
                                val pctText = row.previousMonthDeltaPercent?.let { " (${Formatters.formatSignedPercent(it)})" }.orEmpty()
                                Text(
                                    text = "Vs mês anterior: ${Formatters.formatCurrency(delta)}$pctText",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = OrbitronFontFamily,
                                        fontFeatureSettings = "tnum",
                                        color = TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                )
                            }
                        }
                    }
                }

                if (twoMonthsComparison != null && rows.size >= 2) {
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        accentColor = fuelTheme.primary,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(10.dp),
                        testTag = "two_months_compare_box",
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "COMPARAÇÃO DIRETA ENTRE MESES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 10.sp
                                )
                            )
                            Text("Mês A (Base):", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(rows, key = { "cmpA_${it.monthKey}" }) { item ->
                                    TollFilterChip(
                                        label = item.monthLabel,
                                        selected = item.monthKey == twoMonthsComparison.monthA.monthKey,
                                        accent = fuelTheme.primary,
                                        onClick = { onSelectCompareMonths(item.monthKey, twoMonthsComparison.monthB.monthKey) }
                                    )
                                }
                            }
                            Text("Mês B (Comparado):", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(rows, key = { "cmpB_${it.monthKey}" }) { item ->
                                    TollFilterChip(
                                        label = item.monthLabel,
                                        selected = item.monthKey == twoMonthsComparison.monthB.monthKey,
                                        accent = fuelTheme.highlight,
                                        onClick = { onSelectCompareMonths(twoMonthsComparison.monthA.monthKey, item.monthKey) }
                                    )
                                }
                            }
                            val pctText = twoMonthsComparison.spentDeltaPercent?.let { " (${Formatters.formatSignedPercent(it)})" }.orEmpty()
                            Text(
                                text = "${twoMonthsComparison.monthA.monthLabel} (${Formatters.formatCurrency(twoMonthsComparison.monthA.spentAmount)}) → ${twoMonthsComparison.monthB.monthLabel} (${Formatters.formatCurrency(twoMonthsComparison.monthB.spentAmount)})",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontSize = 10.sp)
                            )
                            Text(
                                text = "Diferença: ${Formatters.formatCurrency(twoMonthsComparison.spentDeltaAmount)}$pctText • ${twoMonthsComparison.passageCountDelta} passagens",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Black,
                                    color = TextPrimary,
                                    fontSize = 10.sp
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
internal fun TollReimbursementHistoryPanel(
    history: List<TollReimbursementHistoryEntity>
) {
    var expanded by remember { mutableStateOf(false) }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false,
        testTag = "toll_reimbursement_history_panel"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { expanded = !expanded }
                    .testTag("btn_toggle_reimbursement_history"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.History, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "HISTÓRICO DE ALTERAÇÕES DE REEMBOLSO",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "${history.size} alteração(ões) registrada(s) localmente",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                        )
                    }
                }
                Text(
                    text = if (expanded) "OCULTAR" else "CONSULTAR",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (history.isEmpty()) {
                        Text(
                            text = "Nenhuma alteração de reembolso registrada ainda.",
                            style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                        )
                    } else {
                        history.take(30).forEach { log ->
                            val isReversal = log.previousReimbursed && !log.newReimbursed
                            val transitionColor = if (isReversal) StatusAmber else StatusGreen
                            val opLabel = if (log.operationType == "BATCH") "EM LOTE" else "INDIVIDUAL"
                            AutovexInsetField(
                                cutCornerSize = 0.dp,
                                cornerRadius = 8.dp,
                                accentColor = transitionColor,
                                hasAccentSeam = true,
                                contentPadding = PaddingValues(9.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${log.concessionaire} • ${Formatters.formatCurrency(log.amount)}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.5.sp
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = opLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = RajdhaniFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = TextSecondary,
                                                fontSize = 9.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Text(
                                        text = "${if (log.previousReimbursed) "Reembolsado" else "Pendente"} → ${if (log.newReimbursed) "Reembolsado" else "Pendente"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        )
                                    )
                                    Text(
                                        text = "Passagem ${log.passageDateText} ${log.passageTimeText} • ${log.batchCode} • Alt. em ${Formatters.formatDate(log.changedAt)}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.5.sp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TollPassageOriginDialog(
    origin: TollPassageOriginInfo,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("dialog_passage_origin"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = TextPrimary)
                Text(
                    text = "ORIGEM DA PASSAGEM",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val isManual = origin.entry.entryOrigin == "MANUAL"
                Text(
                    text = "${origin.entry.concessionaire} • ${Formatters.formatCurrency(origin.entry.amount)}",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                )
                val locationLine = listOfNotNull(
                    "${origin.entry.dateText} ${origin.entry.timeText}",
                    origin.entry.highway.takeIf { it.isNotBlank() && it != "Não informada" },
                    origin.entry.plaza.takeIf { it.isNotBlank() },
                    origin.entry.municipality.takeIf { it.isNotBlank() && it != "Não informado" }
                ).joinToString(" • ")
                Text(
                    text = locationLine,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isManual) {
                            Text("Origem: ${origin.sourcePdfName}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                            if (origin.entry.plaza.isNotBlank()) {
                                Text("Praça de pedágio: ${origin.entry.plaza}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                            }
                            if (origin.entry.paymentMethod.isNotBlank()) {
                                Text("Forma de pagamento: ${origin.entry.paymentMethod}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                            }
                            Text(
                                text = "Registrado em: ${origin.importedAt?.let(Formatters::formatDate) ?: Formatters.formatDate(origin.entry.createdAt)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                            )
                        } else {
                            Text("PDF de origem: ${origin.sourcePdfName}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                            Text("Lote vinculado: ${origin.batchCode}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                            Text("Período/Referência: ${origin.periodLabel}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                            Text(
                                text = "Data de importação: ${origin.importedAt?.let(Formatters::formatDate) ?: "Não registrada"}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                            )
                        }
                        val reimbDateLabel = when {
                            !origin.entry.isReimbursable -> "Não reembolsável"
                            !origin.entry.isReimbursed -> "Pendente de reembolso"
                            origin.entry.reimbursedAt != null -> "Reembolsado em ${Formatters.formatDate(origin.entry.reimbursedAt)}"
                            else -> "Reembolsado (data não registrada)"
                        }
                        Text("Situação: $reimbDateLabel", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                isPrimary = true,
                testTag = "btn_close_passage_origin"
            )
        }
    )
}

@Composable
internal fun TollDuplicatePdfDialog(
    prompt: TollDuplicatePdfPrompt,
    onCancelDuplicate: () -> Unit,
    onProceedAnyway: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onProceedAnyway,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("dialog_duplicate_pdf_alert"),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = TextPrimary)
                Text(
                    text = "PDF POSSIVELMENTE DUPLICADO",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = prompt.matchReason,
                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.SemiBold)
                )
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = StatusAmber,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("PDF selecionado: ${prompt.incomingFileName}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("PDF já cadastrado: ${prompt.existingFileName}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                        Text("Lote correspondente: ${prompt.existingBatchCode}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                        Text("Importado em: ${Formatters.formatDate(prompt.existingImportedAt)}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("Período/Referência: ${prompt.existingWeekLabel}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("Passagens no lote: ${prompt.existingPassagesCount}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "PROSSEGUIR NA PRÉVIA",
                onClick = onProceedAnyway,
                accentColor = StatusAmber,
                isPrimary = true,
                testTag = "btn_proceed_duplicate_pdf"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR IMPORTAÇÃO",
                onClick = onCancelDuplicate,
                accentColor = StatusRed,
                testTag = "btn_cancel_duplicate_pdf"
            )
        }
    )
}

@Composable
internal fun TollDeleteBatchConfirmDialog(
    summary: TollWeeklySummary,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("dialog_delete_toll_batch"),
        title = {
            Text(
                "EXCLUIR RELATÓRIO DE PEDÁGIOS",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Black,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Esta ação removerá o relatório, todas as passagens vinculadas e seu histórico local de reembolso, sem gerar registros órfãos.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = StatusRed,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Arquivo PDF: ${summary.batch.sourceFileName}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                        Text("Lote / Período: ${summary.batch.batchCode} (${summary.batch.weekLabel})", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary))
                        Text("Passagens vinculadas: ${summary.passagesCount}", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                        Text("Valor total: ${Formatters.formatCurrency(summary.totalAmount)}", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                        Text(
                            text = "Status do reembolso: ${summary.reimbursementStatus.label} (${Formatters.formatCurrency(summary.reimbursedAmount)} pago / ${Formatters.formatCurrency(summary.pendingReimbursementAmount)} pendente)",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
                        )
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "EXCLUIR RELATÓRIO",
                onClick = onConfirmDelete,
                accentColor = StatusRed,
                isPrimary = true,
                testTag = "btn_confirm_delete_toll_batch"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = TextMuted,
                testTag = "btn_cancel_delete_toll_batch"
            )
        }
    )
}
