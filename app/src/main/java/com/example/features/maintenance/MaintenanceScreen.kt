package com.example.features.maintenance

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.util.Formatters
import com.example.database.entity.MaintenanceEntryEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenancePlanStatusSnapshot
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType

@Composable
fun MaintenanceScreen(
    uiState: MaintenanceUiState,
    viewModel: MaintenanceViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasNotifPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    LaunchedEffect(uiState.userMessage, uiState.errorMessage) {
        uiState.userMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessages()
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("maintenance_screen"),
        color = Color(0xFF07090C)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                MaintenanceHeader(
                    vehicleLabel = uiState.vehicle?.let {
                        "${it.brand} ${it.model} • ${Formatters.formatNumber(it.currentOdometer, 0)} km"
                    } ?: "Manutenção Preventiva",
                    onNavigateBack = onNavigateBack
                )

                if (uiState.isLoading) {
                    AutovexLoadingState(
                        message = "CARREGANDO MANUTENÇÃO",
                        subtitle = "Sincronizando planos preventivos e serviços registrados...",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(2.dp))
                            MaintenanceSummaryRow(uiState = uiState)
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                            item {
                                NotificationPermissionCard(
                                    onEnableClick = {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AutovexIndustrialButton(
                                    text = "PLANO (${uiState.planSnapshots.size})",
                                    icon = Icons.Filled.Build,
                                    type = if (uiState.selectedTab == 0) IndustrialButtonType.ORANGE_PRIMARY else IndustrialButtonType.STEEL_SECONDARY,
                                    isSelected = uiState.selectedTab == 0,
                                    onClick = { viewModel.selectTab(0) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "tab_maintenance_plan"
                                )
                                AutovexIndustrialButton(
                                    text = "HISTÓRICO (${uiState.historyEntries.size})",
                                    icon = Icons.Filled.History,
                                    type = if (uiState.selectedTab == 1) IndustrialButtonType.ORANGE_PRIMARY else IndustrialButtonType.STEEL_SECONDARY,
                                    isSelected = uiState.selectedTab == 1,
                                    onClick = { viewModel.selectTab(1) },
                                    modifier = Modifier.weight(1f),
                                    testTag = "tab_maintenance_history"
                                )
                            }
                        }

                        if (uiState.selectedTab == 0) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AutovexIndustrialButton(
                                            text = "+ NOVO SERVIÇO",
                                            icon = Icons.Filled.AddCircle,
                                            type = IndustrialButtonType.STEEL_SECONDARY,
                                            onClick = { viewModel.openCreateCustomPlan() },
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_add_custom_maintenance"
                                        )
                                        AutovexIndustrialButton(
                                            text = "COPIAR REGRA",
                                            icon = Icons.Filled.ContentCopy,
                                            type = IndustrialButtonType.STEEL_SECONDARY,
                                            onClick = { viewModel.openCopyConfigDialog() },
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_copy_maintenance_config"
                                        )
                                    }
                                    AutovexIndustrialButton(
                                        text = "+ REGISTRAR MANUTENÇÃO ADICIONAL",
                                        icon = Icons.Filled.Build,
                                        type = IndustrialButtonType.ORANGE_PRIMARY,
                                        onClick = { viewModel.openAdditionalMaintenanceDialog() },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "btn_add_additional_maintenance"
                                    )
                                }
                            }

                            items(
                                items = uiState.planSnapshots,
                                key = { it.plan.itemKey }
                            ) { snapshot ->
                                MaintenancePlanCard(
                                    snapshot = snapshot,
                                    onConfigure = { viewModel.openConfigurePlan(snapshot.plan) },
                                    onConfirmCompletion = { viewModel.openConfirmCompletion(snapshot.plan) },
                                    onDeleteCustom = { viewModel.requestDeleteCustomPlan(snapshot.plan) }
                                )
                            }
                        } else {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AutovexIndustrialButton(
                                        text = "+ REGISTRAR MANUTENÇÃO ADICIONAL",
                                        icon = Icons.Filled.AddCircle,
                                        type = IndustrialButtonType.ORANGE_PRIMARY,
                                        onClick = { viewModel.openAdditionalMaintenanceDialog() },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "btn_add_additional_maintenance_history"
                                    )
                                    HistorySearchAndFilterPanel(
                                        uiState = uiState,
                                        onSearchChanged = viewModel::onHistorySearchChanged,
                                        onItemFilterChanged = viewModel::onHistoryItemFilterChanged
                                    )
                                }
                            }

                            if (uiState.filteredHistory.isEmpty()) {
                                item {
                                    EmptyMaintenanceHistoryCard()
                                }
                            } else {
                                items(
                                    items = uiState.filteredHistory,
                                    key = { it.id }
                                ) { entry ->
                                    MaintenanceHistoryItemCard(
                                        entry = entry,
                                        onEdit = { viewModel.openEditHistory(entry) },
                                        onDelete = { viewModel.requestDeleteHistory(entry) }
                                    )
                                }
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
            )
        }
    }

    if (uiState.showPlanDialog) {
        PlanConfigDialog(
            uiState = uiState,
            onDismiss = viewModel::dismissPlanDialog,
            onNameChanged = viewModel::onPlanNameChanged,
            onCriterionChanged = viewModel::onPlanCriterionChanged,
            onIntervalKmChanged = viewModel::onPlanIntervalKmChanged,
            onIntervalDaysChanged = viewModel::onPlanIntervalDaysChanged,
            onWarningKmChanged = viewModel::onPlanWarningKmChanged,
            onWarningDaysChanged = viewModel::onPlanWarningDaysChanged,
            onLastKmChanged = viewModel::onPlanLastKmChanged,
            onLastDateChanged = viewModel::onPlanLastDateChanged,
            onNextDueKmChanged = viewModel::onPlanNextDueKmChanged,
            onNextDueDateChanged = viewModel::onPlanNextDueDateChanged,
            onNotesChanged = viewModel::onPlanNotesChanged,
            onSave = viewModel::savePlan
        )
    }

    uiState.planToConfirm?.let { plan ->
        ConfirmCompletionDialog(
            plan = plan,
            uiState = uiState,
            onDismiss = viewModel::dismissConfirmCompletion,
            onDateChanged = viewModel::onConfirmDateChanged,
            onKmChanged = viewModel::onConfirmKmChanged,
            onPaidValueChanged = viewModel::onConfirmPaidValueChanged,
            onWorkshopChanged = viewModel::onConfirmWorkshopChanged,
            onNotesChanged = viewModel::onConfirmNotesChanged,
            onIsCorrectiveChanged = viewModel::onConfirmIsCorrectiveChanged,
            onConfirm = viewModel::confirmCompletion
        )
    }

    if (uiState.showAdditionalMaintenanceDialog) {
        AddAdditionalMaintenanceDialog(
            uiState = uiState,
            onDismiss = viewModel::dismissAdditionalMaintenanceDialog,
            onTitleChanged = viewModel::onAdditionalTitleChanged,
            onDateChanged = viewModel::onAdditionalDateChanged,
            onKmChanged = viewModel::onAdditionalKmChanged,
            onPaidValueChanged = viewModel::onAdditionalPaidValueChanged,
            onWorkshopChanged = viewModel::onAdditionalWorkshopChanged,
            onNotesChanged = viewModel::onAdditionalNotesChanged,
            onIsCorrectiveChanged = viewModel::onAdditionalIsCorrectiveChanged,
            onSave = viewModel::saveAdditionalMaintenance
        )
    }

    uiState.historyBeingEdited?.let {
        EditHistoryDialog(
            uiState = uiState,
            onDismiss = viewModel::dismissEditHistory,
            onTitleChanged = viewModel::onEditHistoryTitleChanged,
            onDateChanged = viewModel::onEditHistoryDateChanged,
            onKmChanged = viewModel::onEditHistoryKmChanged,
            onCostChanged = viewModel::onEditHistoryCostChanged,
            onWorkshopChanged = viewModel::onEditHistoryWorkshopChanged,
            onNotesChanged = viewModel::onEditHistoryNotesChanged,
            onIsCorrectiveChanged = viewModel::onEditHistoryIsCorrectiveChanged,
            onSave = viewModel::saveHistoryEdit
        )
    }

    uiState.planToDelete?.let { plan ->
        DeleteConfirmAlertDialog(
            title = "EXCLUIR SERVIÇO",
            message = "Deseja remover '${plan.name}' do plano preventivo?",
            isSubmitting = uiState.isSubmitting,
            onConfirm = viewModel::executeDeleteCustomPlan,
            onDismiss = viewModel::dismissDeleteCustomPlan
        )
    }

    uiState.historyToDelete?.let { entry ->
        DeleteConfirmAlertDialog(
            title = "EXCLUIR REGISTRO DO HISTÓRICO",
            message = "Deseja excluir '${entry.title}' (${Formatters.formatCurrency(entry.cost)})? O lançamento financeiro vinculado também será removido.",
            isSubmitting = uiState.isSubmitting,
            onConfirm = viewModel::executeDeleteHistory,
            onDismiss = viewModel::dismissDeleteHistory
        )
    }

    if (uiState.showCopyConfigDialog) {
        CopyConfigDialog(
            uiState = uiState,
            onDismiss = viewModel::dismissCopyConfigDialog,
            onSelectSourcePlan = viewModel::onCopySourcePlanSelected,
            onCriterionChanged = viewModel::onCopyCriterionChanged,
            onIntervalKmChanged = viewModel::onCopyIntervalKmChanged,
            onIntervalDaysChanged = viewModel::onCopyIntervalDaysChanged,
            onWarningKmChanged = viewModel::onCopyWarningKmChanged,
            onWarningDaysChanged = viewModel::onCopyWarningDaysChanged,
            onToggleTargetPlan = viewModel::toggleCopyTargetPlan,
            onRequestApply = viewModel::requestApplyCopyConfig,
            onConfirmOverwrite = viewModel::executeApplyCopyConfig,
            onDismissOverwrite = viewModel::dismissCopyOverwriteConfirm
        )
    }
}

@Composable
private fun MaintenanceHeader(
    vehicleLabel: String,
    onNavigateBack: () -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 0.dp,
        hasOrangeBottomGlow = true,
        hasRivets = false,
        testTag = "maintenance_header_panel"
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color(0xFFFF9900)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MANUTENÇÃO PREVENTIVA",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFFF0F5FA)
                    )
                )
                Text(
                    text = vehicleLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        color = Color(0xFFFF9900)
                    )
                )
            }
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = "Manutenção",
                tint = Color(0xFFFF9900),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun MaintenanceSummaryRow(uiState: MaintenanceUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusPillBox(
            label = "Vencidas",
            count = uiState.summary.overdueCount,
            color = Color(0xFFFF4444),
            modifier = Modifier.weight(1f)
        )
        StatusPillBox(
            label = "Próximas",
            count = uiState.summary.upcomingCount,
            color = Color(0xFFFFB800),
            modifier = Modifier.weight(1f)
        )
        StatusPillBox(
            label = "Configuradas",
            count = uiState.summary.configuredCount,
            color = Color(0xFF00E5FF),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatusPillBox(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 8.dp,
        accentColor = color,
        hasAccentSeam = true,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = color
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    color = Color(0xFF9EADBD)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NotificationPermissionCard(onEnableClick: () -> Unit) {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = true,
        hasRivets = false,
        testTag = "maintenance_notification_permission_card"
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
                        tint = Color(0xFFFFB800),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "NOTIFICAÇÕES LOCAIS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFB800)
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(Color(0xFFFFB800).copy(alpha = 0.16f))
                        .border(1.dp, Color(0xFFFFB800).copy(alpha = 0.7f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "DESATIVADA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = Color(0xFFFFB800)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = Color(0xFFFFB800),
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ative as notificações locais para receber alertas offline de manutenção próxima ou vencida.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color(0xFFD6E2EE),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                )
            }

            AutovexIndustrialButton(
                text = "ATIVAR NOTIFICAÇÕES",
                icon = Icons.Filled.NotificationsActive,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                onClick = onEnableClick,
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_enable_maintenance_notifications"
            )
        }
    }
}

@Composable
private fun MaintenancePlanCard(
    snapshot: MaintenancePlanStatusSnapshot,
    onConfigure: () -> Unit,
    onConfirmCompletion: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    val plan = snapshot.plan
    val statusColor = when (snapshot.status) {
        MaintenanceDueStatus.OVERDUE -> Color(0xFFFF4444)
        MaintenanceDueStatus.UPCOMING -> Color(0xFFFFB800)
        MaintenanceDueStatus.UP_TO_DATE -> Color(0xFF28E07A)
        MaintenanceDueStatus.NOT_CONFIGURED -> Color(0xFF8CA0B5)
    }

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = snapshot.status == MaintenanceDueStatus.OVERDUE ||
            snapshot.status == MaintenanceDueStatus.UPCOMING,
        testTag = "maintenance_plan_card_${plan.itemKey}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = plan.name,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F6FA)
                        )
                    )
                    Text(
                        text = "Critério: ${snapshot.criterion.label}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF9EADBD),
                            fontSize = 11.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = snapshot.status.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (snapshot.status != MaintenanceDueStatus.NOT_CONFIGURED || plan.lastMaintenanceDate != null) {
                AutovexInsetField(
                    cutCornerSize = 6.dp,
                    cornerRadius = 6.dp,
                    accentColor = Color(0xFF00E5FF),
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val hasLast = plan.lastMaintenanceKm != null || plan.lastMaintenanceDate != null
                        val hasNext = plan.nextDueKm != null || plan.nextDueDate != null

                        if (hasLast || hasNext) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (hasLast) {
                                    val lastKmStr = plan.lastMaintenanceKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--"
                                    val lastDateStr = plan.lastMaintenanceDate?.let { Formatters.formatShortDate(it) } ?: "--"
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "ÚLTIMA REALIZADA",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = Color(0xFF8CA0B5)
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = lastKmStr,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFF2F6FA),
                                                fontSize = 11.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = lastDateStr,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF9EADBD),
                                                fontSize = 10.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                if (hasLast && hasNext) {
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(38.dp)
                                            .background(Color(0xFF243140))
                                    )
                                }

                                if (hasNext) {
                                    val nextKmStr = plan.nextDueKm?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "--"
                                    val nextDateStr = plan.nextDueDate?.let { Formatters.formatShortDate(it) } ?: "--"
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "PRÓXIMA PREVISTA",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = Color(0xFF8CA0B5)
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Text(
                                            text = nextKmStr,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF00E5FF),
                                                fontSize = 11.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = nextDateStr,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                color = Color(0xFF7BE8FF),
                                                fontSize = 10.5.sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }

                        if (plan.lastPaidValue != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0xFF1E2836))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ÚLTIMO VALOR PAGO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = Color(0xFF8CA0B5)
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = Formatters.formatCurrency(plan.lastPaidValue),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFFB800),
                                        fontSize = 11.5.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (plan.notes.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(Color(0xFF1E2836))
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "OBSERVAÇÕES",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        color = Color(0xFF8CA0B5)
                                    )
                                )
                                Text(
                                    text = plan.notes,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFFB5C4D4),
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexIndustrialButton(
                    text = "CONFIGURAR",
                    icon = Icons.Filled.Settings,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onConfigure,
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_config_${plan.itemKey}"
                )
                AutovexIndustrialButton(
                    text = "REALIZADA",
                    icon = Icons.Filled.CheckCircle,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    onClick = onConfirmCompletion,
                    height = 40.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_confirm_${plan.itemKey}"
                )
                if (plan.isCustom) {
                    IconButton(onClick = onDeleteCustom) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "Excluir serviço",
                            tint = Color(0xFFFF4444)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySearchAndFilterPanel(
    uiState: MaintenanceUiState,
    onSearchChanged: (String) -> Unit,
    onItemFilterChanged: (String) -> Unit
) {
    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        hasRivets = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AutovexInsetSearchField(
                value = uiState.historySearchQuery,
                onValueChange = onSearchChanged,
                placeholder = "Buscar serviço, oficina ou observação",
                testTag = "input_maintenance_search",
                clearButtonTestTag = "btn_maintenance_clear_search"
            )

            val filterItems = listOf("TODOS" to "Todos") +
                uiState.planSnapshots.map { it.plan.itemKey to it.plan.name }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filterItems) { (key, label) ->
                    val selected = uiState.historyItemFilter.equals(key, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFFFF6600) else Color(0xFF1E2632))
                            .clickable { onItemFilterChanged(key) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) Color.White else Color(0xFF8CA0B5)
                            )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MaintenanceHistoryItemCard(
    entry: MaintenanceEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor = if (entry.isCorrective) Color(0xFFFF5252) else Color(0xFF00E5FF)

    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = entry.isCorrective,
        testTag = "maintenance_history_item_${entry.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 1. Cabeçalho organizado: título alinhado à esquerda e valor em caixa fixa à direita
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF2F6FA)
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                AutovexInsetField(
                    cutCornerSize = 4.dp,
                    cornerRadius = 6.dp,
                    accentColor = if (entry.cost > 0.0) Color(0xFF00E5FF) else Color(0xFF64778C),
                    hasAccentSeam = entry.cost > 0.0,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = if (entry.cost > 0.0) Formatters.formatCurrency(entry.cost) else "Sem custo",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.5.sp,
                            color = if (entry.cost > 0.0) Color(0xFF00E5FF) else Color(0xFF9EADBD)
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // 2. Selos de classificação em FlowRow sem colidir com data, km ou valor
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (entry.isCorrective) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFFFF5252).copy(alpha = 0.16f))
                            .border(1.dp, Color(0xFFFF5252), RoundedCornerShape(5.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("badge_corrective_${entry.id}")
                    ) {
                        Text(
                            text = "CORRETIVA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 9.5.sp,
                                color = Color(0xFFFF6B6B)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF28E07A).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFF28E07A).copy(alpha = 0.65f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "PREVENTIVA",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color(0xFF28E07A)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (entry.planId == null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF00E5FF).copy(alpha = 0.12f))
                            .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .testTag("badge_additional_${entry.id}")
                    ) {
                        Text(
                            text = "ADICIONAL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color(0xFF00E5FF)
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // 3. Bloco de informações alinhadas em baixo relevo (Data, Odômetro, Oficina, Observações)
            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = accentColor,
                hasAccentSeam = entry.isCorrective,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "DATA DO SERVIÇO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = Color(0xFF8CA0B5)
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = Formatters.formatShortDate(entry.timestamp),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color(0xFFF2F6FA)
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(Color(0xFF243140))
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "ODÔMETRO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = Color(0xFF8CA0B5)
                                ),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${Formatters.formatNumber(entry.odometer, 0)} km",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color(0xFFFF9900)
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (entry.workshop.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFF1E2836))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "OFICINA / LOCAL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = Color(0xFF8CA0B5)
                                )
                            )
                            Text(
                                text = entry.workshop,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFFD6E2EE),
                                    fontSize = 11.5.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (entry.notes.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(Color(0xFF1E2836))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "OBSERVAÇÕES",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.sp,
                                    color = Color(0xFF8CA0B5)
                                )
                            )
                            Text(
                                text = entry.notes,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color(0xFFB5C4D4),
                                    fontSize = 11.5.sp
                                )
                            )
                        }
                    }
                }
            }

            // 4. Barra inferior de ações alinhadas em largura igual
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexIndustrialButton(
                    text = "EDITAR",
                    icon = Icons.Filled.Edit,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onEdit,
                    height = 42.dp,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    testTag = "btn_edit_history_${entry.id}"
                )
                AutovexIndustrialButton(
                    text = "EXCLUIR",
                    icon = Icons.Filled.Delete,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    onClick = onDelete,
                    height = 42.dp,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    testTag = "btn_delete_history_${entry.id}"
                )
            }
        }
    }
}

@Composable
private fun EmptyMaintenanceHistoryCard() {
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Build,
                contentDescription = null,
                tint = Color(0xFF4A586A),
                modifier = Modifier.size(40.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Nenhuma manutenção registrada",
                style = MaterialTheme.typography.titleSmall.copy(color = Color(0xFFC4D2E1))
            )
            Text(
                text = "Confirme uma manutenção no plano preventivo para gravar no histórico.",
                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF8CA0B5), fontSize = 11.5.sp)
            )
        }
    }
}
