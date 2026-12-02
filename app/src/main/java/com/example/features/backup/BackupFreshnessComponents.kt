package com.example.features.backup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.domain.model.BackupFreshnessReport
import com.example.domain.model.BackupFreshnessStatus
import com.example.ui.components.AutovexInsetField
import com.example.ui.theme.GraphiteDark
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextSubtle

fun resolveBackupFreshnessColor(
    status: BackupFreshnessStatus,
    primary: Color
): Color = when (status) {
    BackupFreshnessStatus.UP_TO_DATE -> StatusGreen
    BackupFreshnessStatus.OUTDATED_BY_CHANGES -> StatusRed
    BackupFreshnessStatus.OUTDATED_BY_TIME -> StatusAmber
    BackupFreshnessStatus.NEVER_EXPORTED -> StatusAmber
    BackupFreshnessStatus.UNKNOWN -> primary.takeIf { it != Color.Unspecified } ?: NeonCyan
}

fun resolveBackupFreshnessIcon(status: BackupFreshnessStatus): ImageVector = when (status) {
    BackupFreshnessStatus.UP_TO_DATE -> Icons.Filled.VerifiedUser
    BackupFreshnessStatus.OUTDATED_BY_CHANGES -> Icons.Filled.Warning
    BackupFreshnessStatus.OUTDATED_BY_TIME -> Icons.Filled.Schedule
    BackupFreshnessStatus.NEVER_EXPORTED -> Icons.Filled.CloudOff
    BackupFreshnessStatus.UNKNOWN -> Icons.Filled.HelpOutline
}

/**
 * Painel detalhado da inteligência de backup exibido na [BackupScreen].
 * Separa claramente exportação portátil externa (PORTABLE_SAF) de backup automático/local,
 * expõe alterações comprovadas e informa com transparência a cobertura de monitoramento.
 */
@Composable
fun BackupFreshnessDetailCard(
    report: BackupFreshnessReport,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val motionEnabled = LocalMotionEnabled.current
    val statusColor = resolveBackupFreshnessColor(report.status, fuelTheme.primary)
    val statusIcon = resolveBackupFreshnessIcon(report.status)
    var showCoverageDetails by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_freshness_detail_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cabeçalho de status em baixo-relevo embutido com acento semântico
        AutovexInsetField(
            cornerRadius = 10.dp,
            accentColor = statusColor,
            hasAccentSeam = true,
            showBorder = true,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("backup_freshness_status_badge")
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = report.status.label,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = report.status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = statusColor,
                            letterSpacing = 0.8.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = report.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )

                Text(
                    text = report.reason,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        color = TextSecondary,
                        lineHeight = 17.5.sp
                    )
                )
            }
        }

        // Datas separadas: Exportação portátil vs Backup automático/local
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                accentColor = statusColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("backup_freshness_portable_ts")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "EXPORTAÇÃO PORTÁTIL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = report.lastPortableExportTimestampMs?.let { Formatters.formatDate(it) }
                            ?: "Nunca realizada",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "PORTABLE_SAF (externa)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                accentColor = fuelTheme.secondary,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("backup_freshness_auto_ts")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "BACKUP AUTO / LOCAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextMuted,
                            letterSpacing = 0.6.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = report.lastAutoBackupTimestampMs?.let { Formatters.formatDate(it) }
                            ?: "Nenhum registro",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Armazenamento interno",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 9.sp,
                            color = TextSecondary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Indicador de alterações comprovadas (quando detectadas)
        val provenChanges = report.provenChangesCount
        if (provenChanges != null && provenChanges > 0) {
            AutovexInsetField(
                cornerRadius = 8.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                showBorder = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("backup_freshness_changes_summary")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "ALTERAÇÕES POSTERIORES COMPROVADAS: $provenChanges",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp,
                            color = TextPrimary
                        )
                    )
                    val breakdown = buildList {
                        if (report.adxChangesAfterExportCount > 0) {
                            add("${report.adxChangesAfterExportCount} no log transacional (adx_tx_log)")
                        }
                        if (report.localChangesAfterExportCount > 0) {
                            add("${report.localChangesAfterExportCount} no rastreador local de backup")
                        }
                        if (report.manualOdometerChangesAfterExportCount > 0) {
                            add("${report.manualOdometerChangesAfterExportCount} ajuste(s) manual(is) de odômetro")
                        }
                    }.joinToString(" • ")
                    if (breakdown.isNotEmpty()) {
                        Text(
                            text = breakdown,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 11.sp,
                                color = TextSecondary,
                                lineHeight = 16.sp
                            )
                        )
                    }
                }
            }
        }

        // Orientação objetiva
        Text(
            text = report.guidance,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Normal,
                color = TextSecondary,
                lineHeight = 16.5.sp
            )
        )

        // Bloco transparente e expansível de cobertura de monitoramento
        Surface(
            color = Color(0xFF0E1218),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, Color(0xFF3A434E)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = if (showCoverageDetails) "Ocultar detalhes de cobertura" else "Exibir detalhes de cobertura"
                        ) { showCoverageDetails = !showCoverageDetails }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("backup_freshness_coverage_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (report.hasCompleteMonitoringCoverage) {
                                "COBERTURA DE MONITORAMENTO: INTEGRAL"
                            } else {
                                "COBERTURA DE MONITORAMENTO: PARCIAL"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val coverageSummaryText = if (report.adxMonitoredCount > 0 || report.localTrackerMonitoredCount > 0) {
                            "${report.adxMonitoredCount} ADX • ${report.localTrackerMonitoredCount} rastreador local • ${report.uncoveredSources.size} sem log"
                        } else {
                            "${report.monitoredSources.size} fontes monitoradas • ${report.uncoveredSources.size} sem log de alterações"
                        }
                        Text(
                            text = coverageSummaryText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 10.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = if (showCoverageDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (showCoverageDetails) "Recolher cobertura" else "Expandir cobertura",
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showCoverageDetails,
                    enter = if (motionEnabled) expandVertically() + fadeIn() else EnterTransition.None,
                    exit = if (motionEnabled) shrinkVertically() + fadeOut() else ExitTransition.None
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                        if (report.monitoredSources.isNotEmpty()) {
                            Text(
                                text = "Fontes do backup monitoradas (${report.monitoredSources.size}):",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusGreen
                                )
                            )
                            report.monitoredSources.forEach { source ->
                                Text(
                                    text = "• $source",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }
                        if (report.uncoveredSources.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Fontes do backup sem cobertura de log (${report.uncoveredSources.size}):",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusAmber
                                )
                            )
                            report.uncoveredSources.forEach { source ->
                                Text(
                                    text = "• $source",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 11.sp,
                                        color = TextSecondary
                                    )
                                )
                            }
                        }
                        if (report.excludedFromBackupSources.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Itens fora do backup portátil (${report.excludedFromBackupSources.size}):",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextMuted
                                )
                            )
                            report.excludedFromBackupSources.forEach { source ->
                                Text(
                                    text = "• $source",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 11.sp,
                                        color = TextMuted
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Aviso discreto e informativo no Cockpit ([DashboardScreen]) com acesso direto à tela de backup.
 * Não usa pop-ups, notificações intrusivas nem alertas excessivos.
 */
@Composable
fun BackupFreshnessCompactBanner(
    report: BackupFreshnessReport,
    onNavigateToBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val statusColor = resolveBackupFreshnessColor(report.status, fuelTheme.primary)
    val statusIcon = resolveBackupFreshnessIcon(report.status)

    val compactSubtitle = when (report.status) {
        BackupFreshnessStatus.NEVER_EXPORTED -> {
            if (report.hasAutoBackupOnly) {
                "Apenas backup interno • sem exportação portátil (SAF)"
            } else {
                "Nenhuma exportação portátil externa realizada"
            }
        }
        BackupFreshnessStatus.OUTDATED_BY_CHANGES -> {
            val count = report.provenChangesCount ?: 1
            "$count alteração(ões) após a exportação portátil"
        }
        BackupFreshnessStatus.OUTDATED_BY_TIME -> {
            val days = report.daysSincePortableExport ?: 0
            "$days dia(s) desde a última exportação portátil"
        }
        BackupFreshnessStatus.UP_TO_DATE -> {
            if (report.isAlignedFromRestore && report.lastRestoreTimestampMs != null) {
                "Alinhado à restauração (${Formatters.formatDate(report.lastRestoreTimestampMs)})"
            } else {
                report.lastPortableExportTimestampMs?.let {
                    "Portátil atualizado (${Formatters.formatDate(it)})"
                } ?: "Exportação portátil atualizada"
            }
        }
        BackupFreshnessStatus.UNKNOWN -> {
            report.lastPortableExportTimestampMs?.let {
                "Portátil em ${Formatters.formatDate(it)} • situação inconclusiva"
            } ?: "Situação da exportação portátil inconclusiva"
        }
    }

    AutovexInsetField(
        cornerRadius = 10.dp,
        accentColor = statusColor,
        hasAccentSeam = true,
        showBorder = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = "Abrir tela de backup",
                onClick = onNavigateToBackup
            )
            .testTag("dashboard_backup_freshness_banner")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = statusIcon,
                contentDescription = report.status.label,
                tint = statusColor,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "BACKUP PORTÁTIL • ${report.status.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = statusColor,
                        letterSpacing = 0.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = compactSubtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TextPrimary,
                        lineHeight = 15.5.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "VER",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        color = TextSecondary
                    )
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Ir para tela de backup",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
