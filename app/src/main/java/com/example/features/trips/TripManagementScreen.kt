package com.example.features.trips

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import com.example.ui.components.AutovexDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfModality
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripChartBarItem
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFinancialStatusFilter
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.TripPurposeFilter
import com.example.domain.model.TripTollFilter
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.components.opticalLiquidGlassSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.InterFontFamily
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

@Composable
fun TripManagementScreen(
    uiState: TripUiState,
    onSelectTab: (TripModuleTab) -> Unit = {},
    onSelectReportCategory: (TripReportCategory) -> Unit = {},
    onStartTrip: (origin: String, destination: String, startOdometer: Double, purpose: String, ratePerKm: Double, isResidence: Boolean, notes: String) -> Unit,
    onRequestFinishTrip: (TripEntryEntity) -> Unit = {},
    onDismissFinishTrip: () -> Unit = {},
    onFinishTripWithDayCheck: (tripId: Long, endOdometer: Double, closeDay: Boolean) -> Unit,
    onBeginEditingTrip: (TripEntryEntity) -> Unit = {},
    onCancelEditingTrip: () -> Unit = {},
    onUpdateTrip: (TripEntryEntity) -> Unit = {},
    onSetHomeAddress: (String) -> Unit,
    onMarkDayClosed: () -> Unit,
    onUnmarkDayClosed: () -> Unit,
    onSetShowDayClosedSummary: (Boolean) -> Unit,
    onDeleteTrip: (Long) -> Unit,
    onSearchQueryChange: (String) -> Unit = {},
    onSelectPeriodFilter: (TripPeriodFilter) -> Unit = {},
    onSelectPurposeFilter: (TripPurposeFilter) -> Unit = {},
    onSelectFinancialStatusFilter: (TripFinancialStatusFilter) -> Unit = {},
    onSelectTollFilter: (TripTollFilter) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onRecordReimbursementPayment: (revenueId: Long, amount: Double, notes: String) -> Unit = { _, _, _ -> },
    onToggleReimbursementSelection: (revenueId: Long) -> Unit = {},
    onToggleSelectAllReimbursements: () -> Unit = {},
    onConfirmBatchReimbursementPayment: (notes: String) -> Unit = {},
    onDeleteReimbursementPayment: (paymentId: Long) -> Unit = {},
    onAssignTollToTrip: (tollId: Long, tripId: Long?) -> Unit = { _, _ -> },
    onReassociateTolls: () -> Unit = {},
    onSelectChartBar: (TripChartBarItem?) -> Unit = {},
    onGeneratePdf: (TripPdfModality) -> Unit = {},
    onSavePdfToUri: (GeneratedTripPdf, Uri) -> Unit = { _, _ -> },
    onDismissGeneratedPdf: () -> Unit = {},
    onClearMessages: () -> Unit = {},
    onRefreshGpsStatus: () -> Unit = {},
    onOpenObdConnect: () -> Unit = {},
    onRequestFinishTripFromPerformance: (TripEntryEntity) -> Unit = onRequestFinishTrip,
    onOpenTripSummary: () -> Unit = {},
    onSetCurrentFuelBars: (Int) -> Unit = {},
    onConsumePendingTripSummary: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStartDialog by remember { mutableStateOf(false) }
    var detailItemTarget by remember { mutableStateOf<TripEnrichedItem?>(null) }
    var showHomeDialog by remember { mutableStateOf(false) }
    val fuelTheme = LocalFuelVisualTheme.current

    androidx.compose.runtime.LaunchedEffect(uiState.pendingOpenTripSummary) {
        if (uiState.pendingOpenTripSummary) {
            onConsumePendingTripSummary()
            onOpenTripSummary()
        }
    }

    AutovexHudBackground(modifier = modifier.testTag("trip_management_screen")) {
        if (uiState.isLoading) {
            AutovexLoadingState(
                message = "CARREGANDO VIAGENS",
                subtitle = "Organizando deslocamentos, rotas, relatórios e gráficos...",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("trip_management_scroll"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Cabeçalho do Módulo
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            AutovexGlassIconButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Voltar",
                                onClick = onNavigateBack,
                                tint = TextPrimary,
                                accentColor = fuelTheme.primary,
                                size = 48.dp,
                                testTag = "btn_back_trips"
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "MÓDULO VIAGENS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                        color = TextPrimary
                                    )
                                )
                                Text(
                                    text = "Viagens, Reembolsos, PDFs & Análises",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        color = TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AutovexGlassIconButton(
                                icon = Icons.Filled.Home,
                                contentDescription = "Configurar Residência",
                                onClick = { showHomeDialog = true },
                                tint = TextPrimary,
                                accentColor = fuelTheme.primary,
                                size = 48.dp,
                                testTag = "btn_home_address"
                            )

                            AutovexIndustrialButton(
                                text = "+ NOVO",
                                onClick = { showStartDialog = true },
                                type = IndustrialButtonType.ORANGE_PRIMARY,
                                height = 48.dp,
                                testTag = "btn_start_new_trip"
                            )
                        }
                    }
                }

                // 2. Barra fixa de Abas (PAINEL | TRIP PERFORMANCE | DESLOCAMENTOS | RELATÓRIOS | REEMBOLSOS | GRÁFICOS)
                item {
                    TripModuleTabBar(
                        selectedTab = uiState.selectedTab,
                        onSelectTab = onSelectTab,
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }

                // Mensagem de feedback operacional (sucesso ou erro)
                val feedbackMsg = uiState.errorMessage ?: uiState.successMessage
                if (!feedbackMsg.isNullOrBlank()) {
                    item {
                        val isError = uiState.errorMessage != null
                        val accent = if (isError) StatusRed else StatusGreen
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = accent.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .testTag("banner_trip_feedback")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = feedbackMsg,
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearMessages, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Fechar aviso", tint = TextPrimary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // 3. Conteúdo específico de cada Aba
                when (uiState.selectedTab) {
                    TripModuleTab.PAINEL -> {
                        item {
                            OperationalPanelCard(
                                uiState = uiState,
                                onStartClick = { showStartDialog = true },
                                onRequestFinishClick = onRequestFinishTrip,
                                onEditTripClick = onBeginEditingTrip,
                                onViewDaySummary = { onSetShowDayClosedSummary(true) },
                                onReopenDay = onUnmarkDayClosed,
                                onCloseDay = onMarkDayClosed,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }

                        item {
                            TripSummaryCard(
                                enrichedTrips = uiState.enrichedTrips,
                                reconciliation = uiState.mileageReconciliation,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }

                        item {
                            ReconciledMileagePanel(
                                reconciliation = uiState.mileageReconciliation,
                                panelTag = "panel_reconciled_mileage_painel",
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DESLOCAMENTOS RECENTES",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = TextPrimary
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (!uiState.isDayClosedToday && uiState.activeTrip == null && uiState.trips.isNotEmpty()) {
                                        AutovexGlassActionButton(
                                            text = "ENCERRAR DIA",
                                            onClick = onMarkDayClosed,
                                            accentColor = fuelTheme.primary,
                                            minHeight = 44.dp
                                        )
                                    }
                                    AutovexGlassActionButton(
                                        text = "VER TODOS ➔",
                                        onClick = { onSelectTab(TripModuleTab.DESLOCAMENTOS) },
                                        accentColor = fuelTheme.primary,
                                        minHeight = 44.dp
                                    )
                                }
                            }
                        }

                        val recentItems = uiState.enrichedTrips.take(5)
                        if (recentItems.isEmpty()) {
                            item {
                                EmptyTripsCard(modifier = Modifier.padding(horizontal = 14.dp))
                            }
                        } else {
                            items(recentItems, key = { it.trip.id }) { item ->
                                TripItemCard(
                                    item = item,
                                    onDetails = { detailItemTarget = item },
                                    onEdit = { onBeginEditingTrip(item.trip) },
                                    onDelete = { onDeleteTrip(item.trip.id) },
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    TripModuleTab.TRIP_PERFORMANCE -> {
                        item {
                            TripPerformanceSection(
                                uiState = uiState,
                                onRefreshGpsStatus = onRefreshGpsStatus,
                                onOpenObdConnect = onOpenObdConnect,
                                onRequestFinishTrip = onRequestFinishTripFromPerformance,
                                onSetCurrentFuelBars = onSetCurrentFuelBars
                            )
                        }
                    }

                    TripModuleTab.DESLOCAMENTOS -> {
                        item {
                            TripCombinedFilterBar(
                                filterState = uiState.filterState,
                                showSearch = true,
                                onSearchQueryChange = onSearchQueryChange,
                                onSelectPeriod = onSelectPeriodFilter,
                                onSelectPurpose = onSelectPurposeFilter,
                                onSelectFinancialStatus = onSelectFinancialStatusFilter,
                                onSelectTollFilter = onSelectTollFilter,
                                onClearFilters = onClearFilters
                            )
                        }

                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "HISTÓRICO COMPLETO (${uiState.filteredTrips.size})",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                )
                                if (uiState.activeTrip != null) {
                                    AutovexGlassActionButton(
                                        text = "FINALIZAR ATIVO",
                                        onClick = { onRequestFinishTrip(uiState.activeTrip) },
                                        accentColor = StatusGreen,
                                        minHeight = 44.dp
                                    )
                                }
                            }
                        }

                        if (uiState.filteredTrips.isEmpty()) {
                            item {
                                EmptyTripsCard(
                                    message = if (uiState.trips.isEmpty()) {
                                        "Nenhum deslocamento registrado."
                                    } else {
                                        "Nenhum deslocamento corresponde aos filtros aplicados."
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        } else {
                            items(uiState.filteredTrips, key = { it.trip.id }) { item ->
                                TripItemCard(
                                    item = item,
                                    onDetails = { detailItemTarget = item },
                                    onEdit = { onBeginEditingTrip(item.trip) },
                                    onDelete = { onDeleteTrip(item.trip.id) },
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }

                    TripModuleTab.RELATORIOS -> {
                        item {
                            TripCombinedFilterBar(
                                filterState = uiState.filterState,
                                showSearch = false,
                                onSearchQueryChange = onSearchQueryChange,
                                onSelectPeriod = onSelectPeriodFilter,
                                onSelectPurpose = onSelectPurposeFilter,
                                onSelectFinancialStatus = onSelectFinancialStatusFilter,
                                onSelectTollFilter = onSelectTollFilter,
                                onClearFilters = onClearFilters
                            )
                        }
                        item {
                            TripReportsSection(
                                uiState = uiState,
                                onSelectReportCategory = onSelectReportCategory,
                                onGeneratePdf = onGeneratePdf,
                                onSavePdfToUri = onSavePdfToUri,
                                onDismissGeneratedPdf = onDismissGeneratedPdf,
                                onOpenTripDetail = { item -> detailItemTarget = item }
                            )
                        }
                    }

                    TripModuleTab.REEMBOLSOS -> {
                        item {
                            TripReimbursementsSection(
                                uiState = uiState,
                                onRecordPayment = onRecordReimbursementPayment,
                                onDeletePayment = onDeleteReimbursementPayment,
                                onAssignAmbiguousToll = onAssignTollToTrip,
                                onSyncTollsRetroactively = onReassociateTolls,
                                onToggleReimbursementSelection = onToggleReimbursementSelection,
                                onToggleSelectAllReimbursements = onToggleSelectAllReimbursements,
                                onConfirmBatchPayment = onConfirmBatchReimbursementPayment
                            )
                        }
                    }

                    TripModuleTab.GRAFICOS -> {
                        item {
                            TripCombinedFilterBar(
                                filterState = uiState.filterState,
                                showSearch = false,
                                onSearchQueryChange = onSearchQueryChange,
                                onSelectPeriod = onSelectPeriodFilter,
                                onSelectPurpose = onSelectPurposeFilter,
                                onSelectFinancialStatus = onSelectFinancialStatusFilter,
                                onSelectTollFilter = onSelectTollFilter,
                                onClearFilters = onClearFilters
                            )
                        }
                        item {
                            TripChartsSection(
                                uiState = uiState,
                                onSelectChartBar = onSelectChartBar,
                                onOpenTripDetail = { item -> detailItemTarget = item }
                            )
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(30.dp))
                }
            }
        }
    }

    if (showStartDialog) {
        StartTripDialog(
            suggestedOrigin = uiState.suggestedOrigin,
            suggestedStartOdometer = uiState.suggestedStartOdometer,
            defaultRate = uiState.defaultRatePerKm,
            homeAddress = uiState.homeAddress,
            recentDestinations = uiState.recentDestinations,
            onDismiss = { showStartDialog = false },
            onConfirm = { origin, dest, odo, purpose, rate, isRes, notes ->
                onStartTrip(origin, dest, odo, purpose, rate, isRes, notes)
                showStartDialog = false
            }
        )
    }

    uiState.pendingFinishTrip?.let { trip ->
        FinishTripDialog(
            activeTrip = trip,
            currentVehicleOdometer = uiState.currentVehicleOdometer,
            externalError = uiState.errorMessage,
            onDismiss = onDismissFinishTrip,
            onConfirm = { endOdo, closeDay ->
                onFinishTripWithDayCheck(trip.id, endOdo, closeDay)
            }
        )
    }

    uiState.editingTrip?.let { editingTrip ->
        EditTripDialog(
            trip = editingTrip,
            homeAddress = uiState.homeAddress,
            onDismiss = onCancelEditingTrip,
            onSave = onUpdateTrip
        )
    }

    detailItemTarget?.let { item ->
        TripDetailDialog(
            trip = item.trip,
            associatedTolls = item.associatedTolls,
            receivedAmount = item.receivedAmount,
            onEditClick = {
                detailItemTarget = null
                onBeginEditingTrip(item.trip)
            },
            onDismiss = { detailItemTarget = null }
        )
    }

    if (showHomeDialog) {
        HomeAddressDialog(
            currentHome = uiState.homeAddress,
            onDismiss = { showHomeDialog = false },
            onSave = { newHome ->
                onSetHomeAddress(newHome)
                showHomeDialog = false
            }
        )
    }

    if (uiState.showDayClosedSummaryDialog) {
        DayClosedSummaryDialog(
            trips = uiState.trips,
            onDismiss = { onSetShowDayClosedSummary(false) }
        )
    }
}

@Composable
private fun TripModuleTabBar(
    selectedTab: TripModuleTab,
    onSelectTab: (TripModuleTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("trip_module_tabs_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TripModuleTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Box(
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .opticalLiquidGlassChip(
                        isSelected = selected,
                        accentColor = fuelTheme.primary,
                        cornerRadius = 14.dp
                    )
                    .clickable { onSelectTab(tab) }
                    .testTag(tab.testTag),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (selected) TextPrimary else TextSecondary
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                )
            }
        }
    }
}

@Composable
private fun OperationalPanelCard(
    uiState: TripUiState,
    onStartClick: () -> Unit,
    onRequestFinishClick: (TripEntryEntity) -> Unit,
    onEditTripClick: (TripEntryEntity) -> Unit,
    onViewDaySummary: () -> Unit,
    onReopenDay: () -> Unit,
    onCloseDay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.operationalSnapshot
    when (snapshot.status) {
        TripOperationalStatus.IN_PROGRESS,
        TripOperationalStatus.PENDING_FINALIZATION -> {
            val active = snapshot.subjectTrip ?: uiState.activeTrip ?: return
            val elapsedMin = ((System.currentTimeMillis() - active.startTimestamp) / 60_000L).coerceAtLeast(0L)
            AutovexMetallicPanel(
                modifier = modifier.fillMaxWidth(),
                hasOrangeBottomGlow = true,
                testTag = "panel_active_trip_operations"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (snapshot.status == TripOperationalStatus.PENDING_FINALIZATION) {
                                "FINALIZAÇÃO PENDENTE"
                            } else {
                                "DESLOCAMENTO EM ANDAMENTO"
                            },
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
                            text = "Início ${Formatters.formatDate(active.startTimestamp)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    AutovexInsetField(
                        cutCornerSize = 6.dp,
                        cornerRadius = 0.dp,
                        accentColor = LocalFuelVisualTheme.current.primary,
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${active.origin} ➔ ${active.destination}",
                                style = MaterialTheme.typography.titleSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Odômetro inicial: ${Formatters.formatNumber(active.startOdometer, 0)} km • Tempo decorrido: ${TripAnalyticsEngine.formatDuration(elapsedMin)} • ${active.purpose}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutovexIndustrialButton(
                            text = "EDITAR",
                            icon = Icons.Filled.Edit,
                            onClick = { onEditTripClick(active) },
                            type = IndustrialButtonType.STEEL_SECONDARY,
                            height = 48.dp,
                            modifier = Modifier.weight(0.42f),
                            testTag = "btn_edit_active_trip"
                        )
                        AutovexIndustrialButton(
                            text = "FINALIZAR",
                            icon = Icons.Filled.CheckCircle,
                            onClick = { onRequestFinishClick(active) },
                            type = IndustrialButtonType.ORANGE_PRIMARY,
                            height = 48.dp,
                            modifier = Modifier.weight(0.58f),
                            testTag = "btn_finish_active_trip"
                        )
                    }
                }
            }
        }
        TripOperationalStatus.EDITING -> {
            val editing = snapshot.subjectTrip
            AutovexMetallicPanel(modifier = modifier.fillMaxWidth(), testTag = "panel_editing_trip_operations") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("MODO DE EDIÇÃO ATIVO", style = MaterialTheme.typography.labelMedium.copy(fontFamily = RajdhaniFontFamily, fontWeight = FontWeight.Bold, color = TextPrimary))
                            Text(editing?.let { "${it.origin} ➔ ${it.destination}" } ?: "Alterando registro selecionado", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        }
                    }
                }
            }
        }
        TripOperationalStatus.DAY_CLOSED -> {
            DayClosedCard(
                onViewSummary = onViewDaySummary,
                onReopenDay = onReopenDay,
                modifier = modifier
            )
        }
        TripOperationalStatus.IDLE -> {
            NoActiveTripCard(
                onStartClick = onStartClick,
                onCloseDayClick = onCloseDay,
                hasTripsToday = uiState.trips.isNotEmpty(),
                modifier = modifier
            )
        }
    }
}

@Composable
private fun NoActiveTripCard(
    onStartClick: () -> Unit,
    onCloseDayClick: () -> Unit,
    hasTripsToday: Boolean,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = "panel_no_active_trip"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "NENHUM DESLOCAMENTO ATIVO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Inicie um novo trecho para ativar a telemetria na tela principal.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                AutovexIndustrialButton(
                    text = "INICIAR",
                    icon = Icons.Filled.PlayArrow,
                    onClick = onStartClick,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    height = 48.dp,
                    testTag = "btn_quick_start_trip"
                )
            }
            if (hasTripsToday) {
                AutovexIndustrialButton(
                    text = "ENCERRAR DIA",
                    icon = Icons.Filled.Lock,
                    onClick = onCloseDayClick,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "btn_close_day_panel"
                )
            }
        }
    }
}

@Composable
private fun DayClosedCard(
    onViewSummary: () -> Unit,
    onReopenDay: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        hasOrangeBottomGlow = false,
        testTag = "panel_day_closed"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "DIA ENCERRADO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Todos os deslocamentos do dia foram concluídos.",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexIndustrialButton(
                    text = "RESUMO DO DIA",
                    onClick = onViewSummary,
                    type = IndustrialButtonType.STEEL_SECONDARY,
                    height = 48.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_view_day_summary"
                )
                AutovexIndustrialButton(
                    text = "REABRIR DIA",
                    onClick = onReopenDay,
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    height = 48.dp,
                    modifier = Modifier.weight(1f),
                    testTag = "btn_reopen_day"
                )
            }
        }
    }
}

@Composable
private fun TripSummaryCard(
    enrichedTrips: List<TripEnrichedItem>,
    reconciliation: MileageReconciliationResult?,
    modifier: Modifier = Modifier
) {
    val completed = enrichedTrips.filter { it.isCompleted }
    val totalKm = completed.sumOf { it.distanceKm }
    val work = completed.filter { it.trip.purpose == "TRABALHO" }
    val personal = completed.filter { it.trip.purpose == "PESSOAL" }
    val workKm = work.sumOf { it.distanceKm }
    val personalKm = personal.sumOf { it.distanceKm }
    val workExpectedTotal = work.sumOf { it.totalExpectedReimbursement }
    val avgRate = if (workKm > 0.0) work.sumOf { it.kmExpectedReimbursement } / workKm else 0.99

    val fuelTheme = LocalFuelVisualTheme.current
    val hasBaseline = reconciliation?.hasReliableBaseline == true

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = "panel_trip_summary"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "RESUMO GERAL DE DESLOCAMENTOS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )

            fun formatDeslocamentos(count: Int): String =
                if (count == 1) "1 deslocamento" else "$count deslocamentos"

            if (hasBaseline && reconciliation != null) {
                val startOdo = reconciliation.baselineStartOdometer ?: 0.0
                val endOdo = reconciliation.baselineEndOdometer ?: 0.0
                val personalSubtext = "${formatDeslocamentos(reconciliation.explicitPersonalTripsCount)} · Sem reembolso"

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripMetricBox(
                        label = "KM Total",
                        value = "${Formatters.formatNumber(reconciliation.totalKm, 1)} km",
                        subtext = "Odôm. ${Formatters.formatNumber(startOdo, 0)}–${Formatters.formatNumber(endOdo, 0)} km",
                        modifier = Modifier.weight(1f),
                        testTag = "summary_reconciled_total_km"
                    )
                    TripMetricBox(
                        label = "KM Profissional",
                        value = "${Formatters.formatNumber(reconciliation.workKm, 1)} km",
                        subtext = "${formatDeslocamentos(reconciliation.validWorkTripsCount)} · Reembolsável",
                        modifier = Modifier.weight(1f),
                        accent = fuelTheme.primary,
                        testTag = "summary_reconciled_work_km"
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripMetricBox(
                        label = "KM Pessoais",
                        value = "${Formatters.formatNumber(reconciliation.personalKm, 1)} km",
                        subtext = personalSubtext,
                        modifier = Modifier.weight(1f),
                        accent = ElectricBlue,
                        testTag = "summary_reconciled_personal_km"
                    )
                    TripMetricBox(
                        label = "Reembolso Previsto",
                        value = Formatters.formatCurrency(workExpectedTotal),
                        subtext = "Média ${Formatters.formatCurrency(avgRate)}/km + ped.",
                        modifier = Modifier.weight(1f),
                        accent = StatusGreen,
                        testTag = "summary_expected_reimbursement"
                    )
                }
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripMetricBox(
                        label = "KM Total",
                        value = "Sem baseline",
                        subtext = "${completed.size} concl. (${Formatters.formatNumber(totalKm, 1)} km reg.)",
                        modifier = Modifier.weight(1f),
                        testTag = "summary_reconciled_total_km"
                    )
                    TripMetricBox(
                        label = "KM Profissional",
                        value = "${Formatters.formatNumber(workKm, 1)} km",
                        subtext = "${formatDeslocamentos(work.size)} · Reembolsável",
                        modifier = Modifier.weight(1f),
                        accent = fuelTheme.primary,
                        testTag = "summary_reconciled_work_km"
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripMetricBox(
                        label = "KM Pessoais",
                        value = "${Formatters.formatNumber(personalKm, 1)} km",
                        subtext = "${formatDeslocamentos(personal.size)} · Sem reembolso",
                        modifier = Modifier.weight(1f),
                        accent = ElectricBlue,
                        testTag = "summary_reconciled_personal_km"
                    )
                    TripMetricBox(
                        label = "Reembolso Previsto",
                        value = Formatters.formatCurrency(workExpectedTotal),
                        subtext = "Média ${Formatters.formatCurrency(avgRate)}/km + ped.",
                        modifier = Modifier.weight(1f),
                        accent = StatusGreen,
                        testTag = "summary_expected_reimbursement"
                    )
                }
                Text(
                    text = "Baseline de odômetro insuficiente: exibindo apenas deslocamentos explicitamente registrados.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = StatusAmber,
                        fontSize = 10.sp
                    ),
                    modifier = Modifier.testTag("summary_no_baseline_notice")
                )
            }
        }
    }
}

@Composable
private fun TripMetricBox(
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier,
    accent: Color = TextPrimary,
    testTag: String? = null
) {
    val valueFontSize = when {
        value.length >= 16 -> 10.5.sp
        value.length >= 14 -> 11.sp
        value.length >= 11 -> 12.sp
        else -> 13.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 8.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = accent != TextPrimary,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = valueFontSize,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyTripsCard(
    message: String = "Nenhum deslocamento registrado",
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            Text(
                text = "Toque em + Novo para iniciar seu deslocamento ou ajuste os filtros.",
                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TripItemCard(
    item: TripEnrichedItem,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val trip = item.trip
    val isWork = trip.purpose == "TRABALHO"
    val accent = if (isWork) fuelTheme.primary else Color(0xFFB8CCE6)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .opticalLiquidGlassSurface(cornerRadius = 16.dp, accentColor = accent)
            .clickable(onClick = onDetails)
            .testTag("card_trip_${trip.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = if (trip.isResidence) Icons.Filled.Home else if (isWork) Icons.Filled.BusinessCenter else Icons.Filled.Person,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = trip.destination,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (trip.isResidence) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = fuelTheme.primary.copy(alpha = 0.22f),
                                border = BorderStroke(0.8.dp, fuelTheme.highlight.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "RESIDÊNCIA",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = RajdhaniFontFamily,
                                        fontSize = 10.sp,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${trip.origin} ➔ ${trip.destination}",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary, fontSize = 11.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val timeText = if (trip.endTimestamp != null) {
                        val dur = item.durationMinutes?.let { TripAnalyticsEngine.formatDuration(it) } ?: "—"
                        "${Formatters.formatDate(trip.startTimestamp)} ➔ ${Formatters.formatTimeOnly(trip.endTimestamp)} ($dur)"
                    } else {
                        "${Formatters.formatDate(trip.startTimestamp)} • Em andamento"
                    }
                    Text(
                        text = "$timeText • ${Formatters.formatNumber(item.distanceKm, 1)} km",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = OrbitronFontFamily, fontFeatureSettings = "tnum", color = TextPrimary, fontSize = 10.sp)
                    )
                    if (item.isCompleted) {
                        val tripDistanceKm = trip.endOdometer?.let { end ->
                            (end - trip.startOdometer).takeIf { it.isFinite() && it > 0.0 }
                        } ?: listOfNotNull(
                            trip.gpsDistanceKm?.takeIf { it.isFinite() && it > 0.0 },
                            trip.odometerRecoveredDistanceKm?.takeIf { it.isFinite() && it > 0.0 }
                        ).sum().takeIf { it > 0.0 }
                        val tripFuelLiters = trip.estimatedTotalFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
                            ?: listOfNotNull(
                                trip.estimatedDrivingFuelLiters?.takeIf { it.isFinite() && it > 0.0 },
                                trip.estimatedIdleFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
                            ).takeIf { it.size == 2 }?.sum()?.takeIf { it > 0.0 }
                        val tripAverageKmL = if (tripDistanceKm != null && tripFuelLiters != null) {
                            (tripDistanceKm / tripFuelLiters).takeIf { it.isFinite() && it > 0.0 }
                        } else null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 3.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tripAverageKmL?.let { "CONSUMO MÉDIO: ${String.format(Locale("pt", "BR"), "%.2f", it)} km/L" }
                                    ?: "CONSUMO MÉDIO: NÃO DISPONÍVEL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = OrbitronFontFamily,
                                    color = if (tripAverageKmL != null) fuelTheme.primary else TextSecondary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                            Text(
                                text = "ECU / HISTÓRICO: ${formatFuelEstimateMethod(trip.fuelEstimateMethod)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextSecondary,
                                    fontSize = 9.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.associatedTolls.isNotEmpty()) {
                            Text(
                                text = "Pedágios: ${item.associatedTolls.size} (${Formatters.formatCurrency(item.allTollsTotal)})",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                            )
                        }
                        if (isWork && item.isCompleted) {
                            Text(
                                text = "${Formatters.formatCurrency(item.totalExpectedReimbursement)} • ${item.financialStatus.replace("_", " ")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextPrimary, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AutovexGlassIconButton(
                    icon = Icons.Filled.Edit,
                    contentDescription = "Editar deslocamento",
                    onClick = onEdit,
                    tint = TextPrimary,
                    accentColor = fuelTheme.primary,
                    size = 40.dp,
                    testTag = "btn_edit_trip_${trip.id}"
                )
                AutovexGlassIconButton(
                    icon = Icons.Filled.Delete,
                    contentDescription = "Excluir deslocamento",
                    onClick = onDelete,
                    tint = TextPrimary,
                    accentColor = StatusRed,
                    size = 40.dp,
                    testTag = "btn_delete_trip_${trip.id}"
                )
            }
        }
    }
}

private fun formatFuelEstimateMethod(method: String?): String = when (method) {
    "ECU_INSTANT_ESTIMATE_PLUS_HISTORICAL_FALLBACK", "OBD_INSTANT_PLUS_HISTORICAL_FALLBACK" -> "ECU + histórico"
    "ECU_INSTANT_ESTIMATE", "OBD_INSTANT" -> "ECU"
    "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL" -> "Histórico + marcha lenta"
    "HISTORICAL_CYCLE" -> "Histórico"
    "RPM_IDLE_MODEL_ONLY" -> "Marcha lenta por RPM"
    "UNAVAILABLE", null, "" -> "Dados insuficientes"
    else -> method
}

@Composable
private fun StartTripDialog(
    suggestedOrigin: String,
    suggestedStartOdometer: Double,
    defaultRate: Double,
    homeAddress: String,
    recentDestinations: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (origin: String, destination: String, startOdometer: Double, purpose: String, ratePerKm: Double, isResidence: Boolean, notes: String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var origin by remember { mutableStateOf(suggestedOrigin) }
    var destination by remember { mutableStateOf("") }
    var odometerText by remember { mutableStateOf(String.format(Locale.US, "%.0f", suggestedStartOdometer)) }
    var purpose by remember { mutableStateOf("TRABALHO") }
    var rateText by remember { mutableStateOf(String.format(Locale.US, "%.2f", defaultRate)) }
    var isResidence by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "INICIAR NOVO DESLOCAMENTO",
        icon = Icons.Filled.PlayArrow,
        confirmText = "INICIAR",
        onConfirm = {
            val dest = destination.trim()
            val odo = odometerText.replace(",", ".").toDoubleOrNull()
            val rate = rateText.replace(",", ".").toDoubleOrNull() ?: 0.99
            if (dest.isBlank()) {
                errorMessage = "Informe o destino do deslocamento."
                return@AutovexDialog
            }
            if (odo == null || odo < 0.0) {
                errorMessage = "Informe um odômetro inicial válido."
                return@AutovexDialog
            }
            onConfirm(origin, dest, odo, purpose, rate, isResidence, notes)
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_start_trip",
        confirmButtonTestTag = "btn_confirm_start_trip",
        dismissButtonTestTag = "btn_cancel_start_trip"
    ) {
        if (errorMessage != null) {
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 11.5.sp
                    ),
                    modifier = Modifier.testTag("start_trip_error_text")
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("TRABALHO" to fuelTheme.primary, "PESSOAL" to fuelTheme.primary).forEach { (key, col) ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("chip_start_purpose_${key.lowercase()}")
                        .opticalLiquidGlassChip(
                            isSelected = purpose == key,
                            accentColor = col,
                            cornerRadius = 14.dp
                        )
                        .clickable { purpose = key }
                        .padding(8.dp)
                ) {
                    Text(
                        text = key,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (purpose == key) TextPrimary else TextSecondary
                        )
                    )
                }
            }
        }

        AutovexGlassTextField(
            value = destination,
            onValueChange = {
                destination = it
                errorMessage = null
            },
            label = { Text("Destino *") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_start_destination")
        )

        if (homeAddress.isNotBlank()) {
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        destination = homeAddress
                        isResidence = true
                        errorMessage = null
                    },
                cutCornerSize = 0.dp,
                cornerRadius = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = true,
                contentPadding = PaddingValues(8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Home, contentDescription = "Usar endereço residencial", tint = TextPrimary, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Usar Residência: $homeAddress",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        if (recentDestinations.isNotEmpty()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                recentDestinations.take(3).forEach { recent ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .opticalLiquidGlassChip(
                                isSelected = false,
                                accentColor = fuelTheme.primary,
                                cornerRadius = 10.dp
                            )
                            .clickable {
                                destination = recent
                                errorMessage = null
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = recent,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                color = TextSecondary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { isResidence = !isResidence },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isResidence,
                onCheckedChange = { isResidence = it },
                modifier = Modifier.testTag("chk_start_is_residence")
            )
            Text(
                text = "Este destino é a Residência",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary
                )
            )
        }

        AutovexGlassTextField(
            value = origin,
            onValueChange = { origin = it },
            label = { Text("Origem") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_start_origin")
        )

        AutovexGlassTextField(
            value = odometerText,
            onValueChange = {
                odometerText = it
                errorMessage = null
            },
            label = { Text("Odômetro Inicial (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_start_odometer")
        )

        if (purpose == "TRABALHO") {
            AutovexGlassTextField(
                value = rateText,
                onValueChange = { rateText = it },
                label = { Text("Tarifa por KM (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_start_rate")
            )
        }

        AutovexGlassTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Observações (opcional)") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_start_notes")
        )
    }
}

@Composable
private fun HomeAddressDialog(
    currentHome: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var homeText by remember { mutableStateOf(currentHome) }

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "CONFIGURAR RESIDÊNCIA PADRÃO",
        icon = Icons.Filled.Home,
        confirmText = "SALVAR",
        onConfirm = { onSave(homeText) },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_home_address",
        confirmButtonTestTag = "btn_save_home_address",
        dismissButtonTestTag = "btn_cancel_home_address"
    ) {
        Text(
            text = "Cadastre o endereço da sua residência para identificação rápida e encerramento diário.",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary
            )
        )
        AutovexGlassTextField(
            value = homeText,
            onValueChange = { homeText = it },
            label = { Text("Endereço da Residência") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_home_address")
        )
    }
}

@Composable
private fun DayClosedSummaryDialog(
    trips: List<TripEntryEntity>,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val targetDateStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val targetCal = Calendar.getInstance().apply {
        try {
            time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(targetDateStr) ?: Date()
        } catch (_: Exception) {}
    }
    val startOfDayMs = targetCal.apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val endOfDayMs = startOfDayMs + 24L * 60L * 60L * 1000L

    val todayTrips = trips.filter { it.startTimestamp >= startOfDayMs && it.startTimestamp < endOfDayMs }
    val completedTrips = todayTrips.filter { it.endTimestamp != null && it.endOdometer != null }
    val totalKm = completedTrips.sumOf { ((it.endOdometer ?: it.startOdometer) - it.startOdometer).coerceAtLeast(0.0) }
    val workTrips = completedTrips.filter { it.purpose == "TRABALHO" }
    val workKm = workTrips.sumOf { ((it.endOdometer ?: it.startOdometer) - it.startOdometer).coerceAtLeast(0.0) }
    val workReimbursement = workTrips.sumOf {
        val dist = ((it.endOdometer ?: it.startOdometer) - it.startOdometer).coerceAtLeast(0.0)
        dist * it.ratePerKm
    }
    val firstStart = completedTrips.minOfOrNull { it.startTimestamp } ?: 0L
    val lastEnd = completedTrips.maxOfOrNull { it.endTimestamp ?: 0L } ?: 0L

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "RESUMO INTELIGENTE DO DIA",
        icon = Icons.Filled.CheckCircle,
        confirmText = "FECHAR",
        onConfirm = onDismiss,
        dismissText = null,
        onDismiss = null,
        accentColor = fuelTheme.primary,
        testTag = "dialog_day_closed_summary"
    ) {
        TripDetailLine("Total de Deslocamentos:", "${completedTrips.size}")
        TripDetailLine("Início do Dia:", if (firstStart > 0) Formatters.formatDate(firstStart) else "—")
        TripDetailLine("Término do Dia:", if (lastEnd > 0) Formatters.formatDate(lastEnd) else "—")
        TripDetailLine("KM Total:", "${Formatters.formatNumber(totalKm, 1)} km")
        TripDetailLine("KM Profissional:", "${Formatters.formatNumber(workKm, 1)} km (${workTrips.size} trechos)")
        TripDetailLine("KM Pessoal:", "${Formatters.formatNumber((totalKm - workKm).coerceAtLeast(0.0), 1)} km (${completedTrips.size - workTrips.size} trechos)")
        TripDetailLine("Reembolso KM Previsto:", Formatters.formatCurrency(workReimbursement))
    }
}
