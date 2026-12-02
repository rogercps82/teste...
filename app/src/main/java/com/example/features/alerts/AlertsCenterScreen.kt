package com.example.features.alerts

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.AlertRecordEntity
import com.example.domain.model.AlertCategory
import com.example.domain.model.AlertSeverity
import com.example.features.charts.FilterChipButton
import com.example.maintenance.MaintenanceNotificationHelper
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint

@Composable
fun AlertsCenterScreen(
    uiState: AlertsCenterUiState,
    onSelectStatusTab: (AlertStatusTab) -> Unit,
    onSelectResolvedTab: (Boolean) -> Unit,
    onSelectCategory: (AlertCategory?) -> Unit,
    onSelectAlertForDetail: (AlertRecordEntity?) -> Unit,
    onMarkResolved: (Long) -> Unit,
    onReopenAlert: (Long) -> Unit,
    onToggleMaintenanceAlerts: (Boolean) -> Unit,
    onToggleConsumptionAlerts: (Boolean) -> Unit,
    onToggleCostAlerts: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onNavigateToDestination: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    var hasNotificationPerm by remember {
        mutableStateOf(MaintenanceNotificationHelper.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPerm = granted
    }

    val requestPermissionIfNeeded = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPerm) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val fuelTheme = LocalFuelVisualTheme.current
    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("alerts_center_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AutovexMetallicPanel(
                cutCornerSize = 0.dp,
                hasOrangeBottomGlow = true,
                hasRivets = false,
                testTag = "alerts_header_panel"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        AutovexGlassIconButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            onClick = onNavigateBack,
                            tint = TextPrimary,
                            accentColor = fuelTheme.primary,
                            size = 42.dp,
                            testTag = "btn_back_alerts"
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "CENTRAL DE ALERTAS",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = TextPrimary
                                )
                            )
                            Text(
                                text = "${uiState.activeCount} ativo(s) • ${uiState.manuallyResolvedCount} resolvido(s) • ${uiState.autoNormalizedCount} normalizado(s)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
                                )
                            )
                        }
                    }

                    AutovexGlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "Atualizar análise de alertas",
                        onClick = onSyncNow,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 42.dp,
                        testTag = "btn_sync_alerts"
                    )
                }
            }

            if (uiState.isLoading) {
                AutovexLoadingState(
                    message = "VERIFICANDO ALERTAS",
                    subtitle = "Auditando manutenção, consumo e custos...",
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item { Spacer(modifier = Modifier.height(4.dp)) }

                    if (!hasNotificationPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        item {
                            AutovexMetallicPanel(
                                cutCornerSize = 10.dp,
                                hasOrangeBottomGlow = true,
                                testTag = "panel_notification_permission_banner"
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                                imageVector = Icons.Filled.NotificationsActive,
                                                contentDescription = null,
                                                tint = TextPrimary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "NOTIFICAÇÕES LOCAIS",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFamily = RajdhaniFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(fuelTheme.primary.copy(alpha = 0.22f))
                                                .border(1.dp, fuelTheme.primary.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "PENDENTE",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = RajdhaniFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 9.5.sp,
                                                    color = TextPrimary
                                                ),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    AutovexInsetField(
                                        cutCornerSize = 6.dp,
                                        cornerRadius = 6.dp,
                                        accentColor = fuelTheme.primary,
                                        hasAccentSeam = true,
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Autorize as notificações locais no Android para receber avisos offline mesmo com o aplicativo fechado.",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = TextSecondary,
                                                fontSize = 11.5.sp,
                                                lineHeight = 16.sp
                                            )
                                        )
                                    }
                                    AutovexIndustrialButton(
                                        text = "PERMITIR NOTIFICAÇÕES",
                                        icon = Icons.Filled.Notifications,
                                        type = IndustrialButtonType.ORANGE_PRIMARY,
                                        onClick = { requestPermissionIfNeeded() },
                                        height = 44.dp,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "btn_request_notification_permission"
                                    )
                                }
                            }
                        }
                    }

                    // Preferências de disparo offline
                    item {
                        AutovexMetallicPanel(
                            cutCornerSize = 10.dp,
                            testTag = "panel_alert_preferences"
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "NOTIFICAÇÕES OFFLINE (WORKMANAGER)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                AlertPreferenceRow(
                                    title = "Manutenção Preventiva",
                                    subtitle = "Avisos de revisão próxima ou vencida por KM/data",
                                    checked = uiState.maintenanceAlertsEnabled,
                                    testTag = "switch_alert_maintenance",
                                    onCheckedChange = { enabled ->
                                        onToggleMaintenanceAlerts(enabled)
                                        if (enabled) requestPermissionIfNeeded()
                                    }
                                )
                                AlertPreferenceRow(
                                    title = "Anomalias de Consumo",
                                    subtitle = "Queda progressiva ou oscilação severa de km/L",
                                    checked = uiState.consumptionAlertsEnabled,
                                    testTag = "switch_alert_consumption",
                                    onCheckedChange = { enabled ->
                                        onToggleConsumptionAlerts(enabled)
                                        if (enabled) requestPermissionIfNeeded()
                                    }
                                )
                                AlertPreferenceRow(
                                    title = "Custos & Vencimentos",
                                    subtitle = "Despesas financeiras pendentes ou alta de R$/km",
                                    checked = uiState.costAlertsEnabled,
                                    testTag = "switch_alert_cost",
                                    onCheckedChange = { enabled ->
                                        onToggleCostAlerts(enabled)
                                        if (enabled) requestPermissionIfNeeded()
                                    }
                                )
                            }
                        }
                    }

                    // Tabs de Status do Alerta (4 abas: Ativos, Resolvidos, Normalizados, Histórico)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AlertTabButton(
                                label = "ATIVOS (${uiState.activeCount})",
                                selected = uiState.currentTab == AlertStatusTab.ACTIVE,
                                onClick = {
                                    onSelectStatusTab(AlertStatusTab.ACTIVE)
                                    onSelectResolvedTab(false)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alert_tab_active")
                            )
                            AlertTabButton(
                                label = "RESOLV. (${uiState.manuallyResolvedCount})",
                                selected = uiState.currentTab == AlertStatusTab.RESOLVED,
                                onClick = {
                                    onSelectStatusTab(AlertStatusTab.RESOLVED)
                                    onSelectResolvedTab(true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alert_tab_resolved")
                            )
                            AlertTabButton(
                                label = "NORM. (${uiState.autoNormalizedCount})",
                                selected = uiState.currentTab == AlertStatusTab.NORMALIZED,
                                onClick = {
                                    onSelectStatusTab(AlertStatusTab.NORMALIZED)
                                    onSelectResolvedTab(true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alert_tab_normalized")
                            )
                            AlertTabButton(
                                label = "HIST. (${uiState.totalCount})",
                                selected = uiState.currentTab == AlertStatusTab.HISTORY,
                                onClick = {
                                    onSelectStatusTab(AlertStatusTab.HISTORY)
                                    onSelectResolvedTab(true)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("alert_tab_history")
                            )
                        }
                    }

                    // Filtro por categoria
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChipButton(
                                    label = "Todas",
                                    isSelected = uiState.selectedCategory == null,
                                    onClick = { onSelectCategory(null) },
                                    testTag = "alert_filter_all"
                                )
                            }
                            items(AlertCategory.entries) { cat ->
                                FilterChipButton(
                                    label = cat.label,
                                    isSelected = uiState.selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    testTag = "alert_filter_${cat.id.lowercase()}"
                                )
                            }
                        }
                    }

                    if (uiState.filteredAlerts.isEmpty()) {
                        item {
                            AutovexMetallicPanel(
                                cutCornerSize = 10.dp,
                                testTag = "panel_alerts_empty"
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = TextPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = when (uiState.currentTab) {
                                            AlertStatusTab.ACTIVE -> "Nenhum alerta ativo no momento. O sistema monitora revisões preventivas, consumo, custos pendentes e autonomia de forma contínua."
                                            AlertStatusTab.RESOLVED -> "Nenhum alerta resolvido manualmente neste filtro."
                                            AlertStatusTab.NORMALIZED -> "Nenhum alerta normalizado automaticamente nos ciclos recentes."
                                            AlertStatusTab.HISTORY -> "Nenhum histórico de alerta registrado para este veículo."
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                            }
                        }
                    } else {
                        items(uiState.filteredAlerts, key = { it.id }) { alert ->
                            val uiModel = remember(alert) { AlertMetadataCodec.toUiModel(alert) }
                            AlertRecordCard(
                                alert = alert,
                                uiModel = uiModel,
                                onClickCard = { onSelectAlertForDetail(alert) },
                                onToggleResolved = {
                                    if (alert.isResolved) {
                                        onReopenAlert(alert.id)
                                    } else {
                                        onMarkResolved(alert.id)
                                    }
                                },
                                onNavigateToModule = { route ->
                                    onNavigateToDestination(route)
                                }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(28.dp)) }
                }
            }
        }

        // Modal Detalhado do Alerta
        uiState.selectedAlertForDetail?.let { detailModel ->
            AlertDetailDialog(
                uiModel = detailModel,
                onDismiss = { onSelectAlertForDetail(null) },
                onToggleResolved = {
                    if (detailModel.entity.isResolved) {
                        onReopenAlert(detailModel.entity.id)
                    } else {
                        onMarkResolved(detailModel.entity.id)
                    }
                },
                onNavigateToModule = { route ->
                    onSelectAlertForDetail(null)
                    onNavigateToDestination(route)
                }
            )
        }
    }
}

@Composable
private fun AlertPreferenceRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexInsetField(
        cutCornerSize = 6.dp,
        cornerRadius = 6.dp,
        accentColor = if (checked) fuelTheme.primary else Color(0xFF384656),
        hasAccentSeam = checked,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = fuelTheme.primary.copy(alpha = 0.72f),
                    uncheckedThumbColor = TextSecondary,
                    uncheckedTrackColor = blendDarkCrystalTint(fuelTheme.primary, 0.22f, alpha = 0.75f)
                )
            )
        }
    }
}

@Composable
private fun AlertTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val textColor = if (selected) TextPrimary else TextSecondary

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 44.dp)
            .opticalLiquidGlassChip(
                isSelected = selected,
                accentColor = fuelTheme.primary,
                cornerRadius = 14.dp
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                color = textColor
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun AlertRecordCard(
    alert: AlertRecordEntity,
    uiModel: AlertDetailUiModel,
    onClickCard: () -> Unit,
    onToggleResolved: () -> Unit,
    onNavigateToModule: (String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accentColor = when (uiModel.lifecycleStatus) {
        AlertLifecycleStatus.RESOLVED_MANUALLY -> StatusGreen
        AlertLifecycleStatus.AUTO_NORMALIZED -> fuelTheme.primary
        AlertLifecycleStatus.ACTIVE -> when (uiModel.severity) {
            AlertSeverity.CRITICAL -> Color(0xFFFF4444)
            AlertSeverity.ATTENTION -> Color(0xFFFFB800)
            AlertSeverity.INFO -> fuelTheme.primary
        }
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = !alert.isResolved && uiModel.severity == AlertSeverity.CRITICAL,
        testTag = "alert_card_${alert.id}",
        modifier = Modifier.clickable(onClick = onClickCard)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Linha superior: Tags de Severidade, Categoria, Status e Data
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = accentColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = if (alert.isResolved) uiModel.lifecycleStatus.label.uppercase() else uiModel.severity.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        color = blendDarkCrystalTint(fuelTheme.primary, 0.20f, alpha = 0.72f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, fuelTheme.highlight.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = uiModel.category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = Formatters.formatShortDate(alert.createdAt),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        color = TextMuted
                    )
                )
            }

            // Título do alerta
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = when {
                        alert.isResolved -> Icons.Filled.CheckCircle
                        uiModel.severity == AlertSeverity.INFO -> Icons.Filled.Info
                        else -> Icons.Filled.Warning
                    },
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = uiModel.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }

            // Descrição limpa do alerta
            Text(
                text = uiModel.cleanDescription,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
            )

            // Destaque de métricas observadas quando disponíveis
            if (uiModel.observedValue != null || uiModel.relatedFuel != null) {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 6.dp,
                    accentColor = accentColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = buildString {
                                uiModel.observedValue?.let { append("Medido: $it") }
                                uiModel.referenceValue?.let { append(" (Ref: $it)") }
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextPrimary,
                                fontSize = 10.5.sp,
                                fontFamily = OrbitronFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        uiModel.differencePercent?.let { diff ->
                            Spacer(modifier = Modifier.width(6.dp))
                            val diffSign = if (diff > 0.0) "+${Formatters.formatNumber(diff, 1)}%" else "${Formatters.formatNumber(diff, 1)}%"
                            Text(
                                text = diffSign,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    fontFamily = OxaniumFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Ações: Ver Detalhes, Acessar Módulo e Alternar Resolução
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexIndustrialButton(
                    text = "DETALHES",
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onClickCard,
                    height = 38.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_view_details_${alert.id}"
                )

                uiModel.targetModuleRoute?.let { route ->
                    AutovexIndustrialButton(
                        text = "ACESSAR",
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                        type = IndustrialButtonType.STEEL_SECONDARY,
                        isSelected = true,
                        onClick = { onNavigateToModule(route) },
                        height = 38.dp,
                        modifier = Modifier.weight(1.1f),
                        testTag = "btn_navigate_${alert.id}"
                    )
                }

                AutovexIndustrialButton(
                    text = if (alert.isResolved) "REABRIR" else "RESOLVER",
                    type = if (alert.isResolved) IndustrialButtonType.STEEL_SECONDARY else IndustrialButtonType.ORANGE_PRIMARY,
                    onClick = onToggleResolved,
                    height = 38.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_toggle_alert_${alert.id}"
                )
            }
        }
    }
}

@Composable
private fun AlertDetailDialog(
    uiModel: AlertDetailUiModel,
    onDismiss: () -> Unit,
    onToggleResolved: () -> Unit,
    onNavigateToModule: (String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accentColor = when (uiModel.lifecycleStatus) {
        AlertLifecycleStatus.RESOLVED_MANUALLY -> StatusGreen
        AlertLifecycleStatus.AUTO_NORMALIZED -> fuelTheme.primary
        AlertLifecycleStatus.ACTIVE -> when (uiModel.severity) {
            AlertSeverity.CRITICAL -> Color(0xFFFF4444)
            AlertSeverity.ATTENTION -> Color(0xFFFFB800)
            AlertSeverity.INFO -> fuelTheme.primary
        }
    }

    val moduleName = when (uiModel.targetModuleRoute) {
        "manutencao" -> "MANUTENÇÃO PREVENTIVA"
        "inteligencia" -> "DIAGNÓSTICO VEICULAR"
        "financeiro" -> "DESPESAS FINANCEIRAS"
        "vehicle_profile" -> "PERFIL DO VEÍCULO"
        "abastecer" -> "REGISTRO DE ABASTECIMENTO"
        else -> "MÓDULO RELACIONADO"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {},
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(12.dp),
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header do Modal com status e fechar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = accentColor.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, accentColor.copy(alpha = 0.65f))
                        ) {
                            Text(
                                text = uiModel.lifecycleStatus.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = blendDarkCrystalTint(fuelTheme.primary, 0.20f, alpha = 0.72f),
                            shape = RoundedCornerShape(6.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, fuelTheme.highlight.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = uiModel.category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    AutovexGlassIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Fechar detalhes",
                        onClick = onDismiss,
                        tint = TextPrimary,
                        accentColor = fuelTheme.primary,
                        size = 36.dp,
                        testTag = "btn_close_alert_detail"
                    )
                }

                // Título e data
                Column {
                    Text(
                        text = uiModel.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Black,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Identificado em ${Formatters.formatShortDate(uiModel.identificationDateMs)} • Severidade: ${uiModel.severity.label}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            color = TextMuted,
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum"
                        )
                    )
                }

                // O que foi identificado
                DetailSectionBox(title = "O QUE FOI DETECTADO") {
                    Text(
                        text = uiModel.cleanDescription,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    )
                }

                // Métricas e parâmetros observados
                DetailSectionBox(title = "MÉTRICAS DO VEÍCULO") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        uiModel.observedValue?.let {
                            MetricParamRow("Valor Observado", it, TextPrimary)
                        }
                        uiModel.referenceValue?.let {
                            MetricParamRow("Valor de Referência", it, TextSecondary)
                        }
                        uiModel.differencePercent?.let { diff ->
                            val diffText = if (diff > 0.0) "+${Formatters.formatNumber(diff, 1)}%" else "${Formatters.formatNumber(diff, 1)}%"
                            MetricParamRow("Diferença Percentual", diffText, TextPrimary)
                        }
                        uiModel.relatedFuel?.let {
                            MetricParamRow("Combustível Analisado", it, TextPrimary)
                        }
                        uiModel.relatedKm?.let { km ->
                            MetricParamRow("Odômetro Registrado", "${Formatters.formatNumber(km, 0)} km", TextSecondary)
                        }
                        uiModel.analyzedPeriod?.let { period ->
                            MetricParamRow("Período Analisado", period, TextMuted)
                        }
                    }
                }

                // Recomendação prática
                if (uiModel.recommendation.isNotBlank()) {
                    DetailSectionBox(title = "ORIENTAÇÃO PRÁTICA") {
                        Text(
                            text = uiModel.recommendation,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        )
                    }
                }

                // Botões de Ação no Modal
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiModel.targetModuleRoute?.let { route ->
                        AutovexIndustrialButton(
                            text = "IR PARA $moduleName",
                            icon = Icons.AutoMirrored.Filled.OpenInNew,
                            type = IndustrialButtonType.ORANGE_PRIMARY,
                            onClick = { onNavigateToModule(route) },
                            height = 44.dp,
                            testTag = "btn_modal_navigate_module"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AutovexIndustrialButton(
                            text = if (uiModel.entity.isResolved) "REABRIR ALERTA" else "MARCAR COMO RESOLVIDO",
                            type = if (uiModel.entity.isResolved) IndustrialButtonType.STEEL_SECONDARY else IndustrialButtonType.ORANGE_PRIMARY,
                            onClick = {
                                onToggleResolved()
                                onDismiss()
                            },
                            height = 42.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "btn_modal_toggle_resolved"
                        )

                        AutovexIndustrialButton(
                            text = "FECHAR",
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            onClick = onDismiss,
                            height = 42.dp,
                            modifier = Modifier.weight(0.7f),
                            testTag = "btn_modal_dismiss"
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun DetailSectionBox(
    title: String,
    content: @Composable () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = fuelTheme.primary,
        hasAccentSeam = false,
        contentPadding = PaddingValues(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.5.sp,
                    color = TextPrimary
                )
            )
            content()
        }
    }
}

@Composable
private fun MetricParamRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.5.sp
            )
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(
                color = valueColor,
                fontWeight = FontWeight.Bold,
                fontFamily = OrbitronFontFamily,
                fontFeatureSettings = "tnum",
                fontSize = 11.5.sp
            )
        )
    }
}
