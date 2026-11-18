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
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfModality
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripChartBarItem
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFinancialStatusFilter
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.TripPurposeFilter
import com.example.domain.model.TripTollFilter
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import java.util.Locale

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
    onDeleteReimbursementPayment: (paymentId: Long) -> Unit = {},
    onAssignTollToTrip: (tollId: Long, tripId: Long?) -> Unit = { _, _ -> },
    onReassociateTolls: () -> Unit = {},
    onSelectChartBar: (TripChartBarItem?) -> Unit = {},
    onGeneratePdf: (TripPdfModality) -> Unit = {},
    onSavePdfToUri: (GeneratedTripPdf, Uri) -> Unit = { _, _ -> },
    onDismissGeneratedPdf: () -> Unit = {},
    onClearMessages: () -> Unit = {},
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStartDialog by remember { mutableStateOf(false) }
    var detailItemTarget by remember { mutableStateOf<TripEnrichedItem?>(null) }
    var showHomeDialog by remember { mutableStateOf(false) }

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
                            IconButton(
                                onClick = onNavigateBack,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                    .background(Color(0xFF1D2430))
                                    .border(1.dp, Color(0xFF384656), CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                    .testTag("btn_back_trips")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = Color(0xFFFF8800))
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "MÓDULO VIAGENS",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Black,
                                        letterSpacing = 1.2.sp,
                                        color = Color(0xFFF1F5FA)
                                    )
                                )
                                Text(
                                    text = "Viagens, Reembolsos, PDFs & Análises",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        color = Color(0xFF9EAEC2)
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showHomeDialog = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                    .background(Color(0xFF1D2430))
                                    .border(1.dp, Color(0xFF00E5FF).copy(alpha = 0.5f), CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp))
                                    .testTag("btn_home_address")
                            ) {
                                Icon(Icons.Filled.Home, contentDescription = "Configurar Residência", tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                            }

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

                // 2. Barra fixa de 5 Abas (PAINEL | DESLOCAMENTOS | RELATÓRIOS | REEMBOLSOS | GRÁFICOS)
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
                        val accent = if (isError) Color(0xFFFF5252) else Color(0xFF4CAF50)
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
                                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA)),
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = onClearMessages, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Filled.Close, contentDescription = "Fechar aviso", tint = accent, modifier = Modifier.size(16.dp))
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
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFFF9900)
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (!uiState.isDayClosedToday && uiState.activeTrip == null && uiState.trips.isNotEmpty()) {
                                        TextButton(onClick = onMarkDayClosed) {
                                            Text("ENCERRAR DIA", color = Color(0xFF00E5FF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    TextButton(onClick = { onSelectTab(TripModuleTab.DESLOCAMENTOS) }) {
                                        Text("VER TODOS ➔", color = Color(0xFFFF9900), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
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
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFF9900)
                                    )
                                )
                                if (uiState.activeTrip != null) {
                                    TextButton(onClick = { onRequestFinishTrip(uiState.activeTrip) }) {
                                        Text("FINALIZAR ATIVO", color = Color(0xFF4CAF50), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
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
                                onSyncTollsRetroactively = onReassociateTolls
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
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("trip_module_tabs_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TripModuleTab.entries.forEach { tab ->
            val selected = selectedTab == tab
            Surface(
                shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                color = if (selected) Color(0xFFFF7A00) else Color(0xFF141A24),
                border = BorderStroke(1.dp, if (selected) Color(0xFFFFAA00) else Color(0xFF2B3848)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onSelectTab(tab) }
                    .testTag(tab.testTag)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            color = if (selected) Color.Black else Color(0xFFC2CFDE)
                        )
                    )
                }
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
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF00E5FF)
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Início ${Formatters.formatDate(active.startTimestamp)}",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9EB0C4), fontSize = 10.sp),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    AutovexInsetField(
                        cutCornerSize = 6.dp,
                        cornerRadius = 0.dp,
                        accentColor = Color(0xFF00E5FF),
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "${active.origin} ➔ ${active.destination}",
                                style = MaterialTheme.typography.titleSmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Odômetro inicial: ${Formatters.formatNumber(active.startOdometer, 0)} km • Tempo decorrido: ${TripAnalyticsEngine.formatDuration(elapsedMin)} • ${active.purpose}",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFA9B9CA), fontSize = 11.sp)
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
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("MODO DE EDIÇÃO ATIVO", style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black, color = Color(0xFF00E5FF)))
                            Text(editing?.let { "${it.origin} ➔ ${it.destination}" } ?: "Alterando registro selecionado", style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4)))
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
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color(0xFF9EAEC2)
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Inicie um novo trecho para ativar a telemetria na tela principal.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF6B7A8D), fontSize = 11.sp)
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
                Icon(Icons.Filled.Lock, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "DIA ENCERRADO",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.5.sp,
                            color = Color(0xFF4CAF50)
                        )
                    )
                    Text(
                        text = "Todos os deslocamentos do dia foram concluídos.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4), fontSize = 11.sp)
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
    modifier: Modifier = Modifier
) {
    val completed = enrichedTrips.filter { it.isCompleted }
    val totalKm = completed.sumOf { it.distanceKm }
    val work = completed.filter { it.trip.purpose == "TRABALHO" }
    val workKm = work.sumOf { it.distanceKm }
    val workExpectedTotal = work.sumOf { it.totalExpectedReimbursement }
    val avgRate = if (workKm > 0.0) work.sumOf { it.kmExpectedReimbursement } / workKm else 0.99

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = "panel_trip_summary"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "RESUMO GERAL DE DESLOCAMENTOS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = Color(0xFFFF9900)
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripMetricBox("KM Total", "${Formatters.formatNumber(totalKm, 1)} km", "${completed.size} concluídas", Modifier.weight(1f))
                TripMetricBox("KM Profissional", "${Formatters.formatNumber(workKm, 1)} km", "${work.size} trabalho", Modifier.weight(1f), accent = Color(0xFFFF7A00))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripMetricBox("Reembolso Previsto", Formatters.formatCurrency(workExpectedTotal), "Média ${Formatters.formatCurrency(avgRate)}/km + ped.", Modifier.weight(1f), accent = Color(0xFF00E5FF))
                TripMetricBox("Desloc. Pessoais", "${completed.size - work.size}", "Sem reembolso", Modifier.weight(1f))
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
    accent: Color = Color(0xFFF1F5FA)
) {
    val valueFontSize = when {
        value.length >= 14 -> 11.sp
        value.length >= 11 -> 12.sp
        else -> 13.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 8.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = accent != Color(0xFFF1F5FA),
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = Color(0xFF9EB0C4)),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    fontSize = valueFontSize,
                    color = accent
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, color = Color(0xFF6B7A8D)),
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
    Surface(
        shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp),
        color = Color(0xFF141922),
        border = BorderStroke(1.dp, Color(0xFF283444)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = Color(0xFF6B7A8D), modifier = Modifier.size(36.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFF9EAEC2), fontWeight = FontWeight.Bold), textAlign = TextAlign.Center)
            Text(
                text = "Toque em + Novo para iniciar seu deslocamento ou ajuste os filtros.",
                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF6B7A8D)),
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
    val trip = item.trip
    val isWork = trip.purpose == "TRABALHO"
    val accent = if (isWork) Color(0xFFFF7A00) else Color(0xFF00E5FF)

    Surface(
        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp),
        color = Color(0xFF141922),
        border = BorderStroke(1.dp, Color(0xFF283444)),
        modifier = modifier
            .fillMaxWidth()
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
                    color = accent.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = if (trip.isResidence) Icons.Filled.Home else if (isWork) Icons.Filled.BusinessCenter else Icons.Filled.Person,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(18.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = trip.destination,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, color = Color(0xFFF1F5FA), fontSize = 13.5.sp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (trip.isResidence) {
                            Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFF00E5FF).copy(alpha = 0.2f)) {
                                Text(
                                    text = "RESIDÊNCIA",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold),
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${trip.origin} ➔ ${trip.destination}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4), fontSize = 11.sp),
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
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace, color = accent, fontSize = 10.sp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (item.associatedTolls.isNotEmpty()) {
                            Text(
                                text = "Pedágios: ${item.associatedTolls.size} (${Formatters.formatCurrency(item.allTollsTotal)})",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp)
                            )
                        }
                        if (isWork && item.isCompleted) {
                            val badgeColor = when (item.financialStatus) {
                                "RECEBIDA" -> Color(0xFF4CAF50)
                                "PARCIALMENTE_RECEBIDA" -> Color(0xFF00E5FF)
                                else -> Color(0xFFFFB300)
                            }
                            Text(
                                text = "${Formatters.formatCurrency(item.totalExpectedReimbursement)} • ${item.financialStatus.replace("_", " ")}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = badgeColor, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_edit_trip_${trip.id}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar deslocamento", tint = Color(0xFF00E5FF), modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("btn_delete_trip_${trip.id}")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Excluir deslocamento", tint = Color(0xFF8A99AC), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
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
    var origin by remember { mutableStateOf(suggestedOrigin) }
    var destination by remember { mutableStateOf("") }
    var odometerText by remember { mutableStateOf(String.format(Locale.US, "%.0f", suggestedStartOdometer)) }
    var purpose by remember { mutableStateOf("TRABALHO") }
    var rateText by remember { mutableStateOf(String.format(Locale.US, "%.2f", defaultRate)) }
    var isResidence by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "INICIAR NOVO DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFF9900))
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = Color(0xFFFF5252), fontSize = 11.5.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("TRABALHO" to Color(0xFFFF7A00), "PESSOAL" to Color(0xFF00E5FF)).forEach { (key, col) ->
                        Surface(
                            shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
                            color = if (purpose == key) col else Color(0xFF1D2430),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable { purpose = key }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (purpose == key) Color.Black else Color(0xFF9EAEC2)
                                    )
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destino *") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("input_start_destination")
                )

                if (homeAddress.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                destination = homeAddress
                                isResidence = true
                            }
                            .background(Color(0xFF10161F), RoundedCornerShape(4.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Usar Residência: $homeAddress",
                            style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        )
                    }
                }

                if (recentDestinations.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        recentDestinations.take(3).forEach { recent ->
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = Color(0xFF1D2430),
                                modifier = Modifier.clickable { destination = recent }
                            ) {
                                Text(
                                    text = recent,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = Color(0xFFC5D2E2)),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isResidence, onCheckedChange = { isResidence = it })
                    Text(text = "Este destino é a Residência", style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA)))
                }

                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("Origem") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = odometerText,
                    onValueChange = { odometerText = it },
                    label = { Text("Odômetro Inicial (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (purpose == "TRABALHO") {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Tarifa por KM (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = tripFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val dest = destination.trim()
                    val odo = odometerText.replace(",", ".").toDoubleOrNull()
                    val rate = rateText.replace(",", ".").toDoubleOrNull() ?: 0.99
                    if (dest.isBlank()) {
                        errorMessage = "Informe o destino do deslocamento."
                        return@TextButton
                    }
                    if (odo == null || odo < 0.0) {
                        errorMessage = "Informe um odômetro inicial válido."
                        return@TextButton
                    }
                    onConfirm(origin, dest, odo, purpose, rate, isResidence, notes)
                },
                modifier = Modifier.testTag("btn_confirm_start_trip")
            ) {
                Text("INICIAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun HomeAddressDialog(
    currentHome: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var homeText by remember { mutableStateOf(currentHome) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "CONFIGURAR RESIDÊNCIA PADRÃO",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFFFF9900))
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cadastre o endereço da sua residência para identificação rápida e encerramento diário.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4))
                )
                OutlinedTextField(
                    value = homeText,
                    onValueChange = { homeText = it },
                    label = { Text("Endereço da Residência") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(homeText) }) {
                Text("SALVAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun DayClosedSummaryDialog(
    trips: List<TripEntryEntity>,
    onDismiss: () -> Unit
) {
    val nowMillis = System.currentTimeMillis()
    val todayTrips = trips.filter { TripOperationalCoordinator.isSameCalendarDay(it.startTimestamp, nowMillis) }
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "RESUMO INTELIGENTE DO DIA",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF4CAF50))
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TripDetailLine("Total de Deslocamentos:", "${completedTrips.size}")
                TripDetailLine("Início do Dia:", if (firstStart > 0) Formatters.formatDate(firstStart) else "—")
                TripDetailLine("Término do Dia:", if (lastEnd > 0) Formatters.formatDate(lastEnd) else "—")
                TripDetailLine("KM Total:", "${Formatters.formatNumber(totalKm, 1)} km")
                TripDetailLine("KM Profissional:", "${Formatters.formatNumber(workKm, 1)} km (${workTrips.size} trechos)")
                TripDetailLine("KM Pessoal:", "${Formatters.formatNumber((totalKm - workKm).coerceAtLeast(0.0), 1)} km (${completedTrips.size - workTrips.size} trechos)")
                TripDetailLine("Reembolso KM Previsto:", Formatters.formatCurrency(workReimbursement))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("FECHAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        }
    )
}
