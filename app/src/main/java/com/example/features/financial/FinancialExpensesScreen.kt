package com.example.features.financial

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.domain.model.FinancialExpenseCategory
import com.example.domain.model.RealCostPeriodFilter
import com.example.domain.model.ReimbursableTollsSummary
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.components.opticalLiquidGlassSurface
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
fun FinancialExpensesScreen(
    uiState: FinancialUiState,
    onSetPeriodFilter: (RealCostPeriodFilter) -> Unit,
    onSetCustomDateRange: (Long, Long) -> Unit,
    onSetFilterMode: (FinancialFilterMode) -> Unit,
    onSetCategoryFilter: (String) -> Unit,
    onSaveManualExpense: (
        editingEntry: FinancialEntryEntity?,
        category: FinancialExpenseCategory,
        description: String,
        amountRaw: String,
        timestampMs: Long,
        isPaid: Boolean,
        dueDateMs: Long?,
        notes: String
    ) -> Unit,
    onDeleteManualExpense: (Long) -> Unit,
    onTogglePaidStatus: (FinancialEntryEntity) -> Unit,
    onNavigateBack: () -> Unit,
    onDismissMessage: () -> Unit,
    modifier: Modifier = Modifier,
    onNavigateToTolls: () -> Unit = {},
    onToggleTollReimbursed: (TollEntryEntity) -> Unit = {}
) {
    BackHandler(onBack = onNavigateBack)

    val fuelTheme = LocalFuelVisualTheme.current
    var selectedTabIndex by remember { mutableStateOf(0) }
    var showCustomStartPicker by remember { mutableStateOf(false) }
    var showCustomEndPicker by remember { mutableStateOf(false) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<FinancialEntryEntity?>(null) }
    var entryToDelete by remember { mutableStateOf<FinancialEntryEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage, uiState.errorMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
        uiState.errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            onDismissMessage()
        }
    }

    AutovexHudBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("financial_screen")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                AutovexMetallicPanel(
                    cutCornerSize = 0.dp,
                    hasOrangeBottomGlow = true,
                    hasRivets = false,
                    testTag = "financial_header_panel"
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
                            testTag = "btn_back_financial"
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FINANCEIRO & CUSTO REAL",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Custo total por km, categorias e despesas do veículo",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.5.sp,
                                    color = TextSecondary
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.MonetizationOn,
                            contentDescription = "Financeiro",
                            tint = TextPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                val analysis = uiState.realCostAnalysis
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinancialTabButton(
                        label = "CUSTO REAL",
                        selected = selectedTabIndex == 0,
                        accent = fuelTheme.primary,
                        testTag = "tab_financial_real_cost",
                        onClick = { selectedTabIndex = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    FinancialTabButton(
                        label = "AVULSAS",
                        selected = selectedTabIndex == 1,
                        accent = fuelTheme.primary,
                        testTag = "tab_financial_manual_expenses",
                        onClick = { selectedTabIndex = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    FinancialTabButton(
                        label = "PEDÁGIOS",
                        selected = selectedTabIndex == 2,
                        accent = fuelTheme.primary,
                        testTag = "tab_financial_tolls",
                        onClick = { selectedTabIndex = 2 },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (uiState.isLoading) {
                    AutovexLoadingState(
                        message = "APURANDO CUSTO REAL",
                        subtitle = "Consolidando combustível, manutenção, pedágios e despesas...",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp)
                            .testTag("financial_list_container"),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (selectedTabIndex == 0) {
                            item {
                                RealCostPeriodFilterBar(
                                    selectedPeriod = uiState.periodFilter,
                                    periodLabel = analysis.periodLabel,
                                    customStartMs = uiState.customStartMs,
                                    customEndMs = uiState.customEndMs,
                                    onSelectPeriod = onSetPeriodFilter,
                                    onPickStartDate = { showCustomStartPicker = true },
                                    onPickEndDate = { showCustomEndPicker = true }
                                )
                            }

                            item {
                                ThreePartCostSeparationPanel(analysis = analysis)
                            }

                            item {
                                CategoryShareAndDonutPanel(analysis = analysis)
                            }

                            analysis.periodComparison?.let { comparison ->
                                item {
                                    PeriodComparisonPanel(comparison = comparison)
                                }
                            }

                            item {
                                MonthlyCostEvolutionPanel(points = analysis.monthlyEvolution)
                            }

                            item {
                                UnassociatedAndMethodologyPanel(analysis = analysis)
                            }

                            item {
                                AutovexIndustrialButton(
                                    text = "+ REGISTRAR DESPESA AVULSA",
                                    icon = Icons.Filled.Add,
                                    type = IndustrialButtonType.ORANGE_PRIMARY,
                                    onClick = {
                                        editingEntry = null
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "btn_add_financial_expense"
                                )
                            }
                        } else if (selectedTabIndex == 1) {
                            item {
                                AutovexIndustrialButton(
                                    text = "+ NOVA DESPESA DO VEÍCULO",
                                    icon = Icons.Filled.Add,
                                    type = IndustrialButtonType.ORANGE_PRIMARY,
                                    onClick = {
                                        editingEntry = null
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "btn_add_financial_expense"
                                )
                            }

                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(FinancialFilterMode.entries) { mode ->
                                            val selected = uiState.filterMode == mode
                                            FinancialFilterChip(
                                                label = mode.label,
                                                selected = selected,
                                                accent = fuelTheme.primary,
                                                testTag = "fin_mode_${mode.name.lowercase()}",
                                                onClick = { onSetFilterMode(mode) }
                                            )
                                        }
                                    }
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item {
                                            FinancialFilterChip(
                                                label = "Todas",
                                                selected = uiState.categoryFilter == "TODAS",
                                                accent = fuelTheme.primary,
                                                testTag = "fin_cat_all",
                                                onClick = { onSetCategoryFilter("TODAS") }
                                            )
                                        }
                                        items(FinancialExpenseCategory.entries) { cat ->
                                            FinancialFilterChip(
                                                label = cat.label,
                                                selected = uiState.categoryFilter == cat.id,
                                                accent = fuelTheme.primary,
                                                testTag = "fin_cat_${cat.id.lowercase()}",
                                                onClick = { onSetCategoryFilter(cat.id) }
                                            )
                                        }
                                    }
                                }
                            }

                            if (uiState.manualExpenses.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .opticalLiquidGlassSurface(cornerRadius = 16.dp)
                                            .testTag("financial_empty_state")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AttachMoney,
                                                contentDescription = null,
                                                tint = TextMuted,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Text(
                                                text = "Nenhuma despesa avulsa cadastrada neste filtro.",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                                            )
                                            Text(
                                                text = "Registre IPVA, seguro, licenciamento, estacionamento, multas ou acessórios.",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(uiState.manualExpenses, key = { it.id }) { expense ->
                                    ManualExpenseCard(
                                        expense = expense,
                                        onEdit = {
                                            editingEntry = expense
                                            showEditorDialog = true
                                        },
                                        onDelete = { entryToDelete = expense },
                                        onTogglePaid = { onTogglePaidStatus(expense) }
                                    )
                                }
                            }

                            if (uiState.linkedMaintenanceExpensesCount > 0) {
                                item {
                                    Text(
                                        text = "Nota de transparência: ${uiState.linkedMaintenanceExpensesCount} lançamento(s) vinculado(s) à Manutenção são contabilizados na categoria Manutenção sem duplicidade.",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            color = TextMuted
                                        ),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        } else if (selectedTabIndex == 2) {
                            item {
                                ReimbursableTollsOverviewPanel(
                                    summary = uiState.reimbursableTolls,
                                    onOpenTollModule = onNavigateToTolls
                                )
                            }

                            if (uiState.reimbursableTolls.recentEntries.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .opticalLiquidGlassSurface(cornerRadius = 16.dp)
                                            .testTag("financial_tolls_empty_state")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextMuted, modifier = Modifier.size(28.dp))
                                            Text(
                                                text = "Nenhum pedágio importado ainda.",
                                                style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                                            )
                                            Text(
                                                text = "Importe extratos PDF da Veloe em Gestão de Pedágios para acompanhar valores pagos e reembolsáveis.",
                                                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted)
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(uiState.reimbursableTolls.recentEntries.take(50), key = { "fin_toll_${it.id}" }) { toll ->
                                    FinancialTollEntryRow(
                                        entry = toll,
                                        onToggleReimbursed = { onToggleTollReimbursed(toll) }
                                    )
                                }
                            }
                        }

                        item { Spacer(modifier = Modifier.height(24.dp)) }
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

    if (showEditorDialog) {
        FinancialExpenseEditorDialog(
            initialEntry = editingEntry,
            isSubmitting = uiState.isSubmitting,
            onDismiss = { showEditorDialog = false },
            onConfirm = { category, description, amountRaw, timestampMs, isPaid, dueDateMs, notes ->
                onSaveManualExpense(
                    editingEntry,
                    category,
                    description,
                    amountRaw,
                    timestampMs,
                    isPaid,
                    dueDateMs,
                    notes
                )
                showEditorDialog = false
            }
        )
    }

    entryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "EXCLUIR DESPESA",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            },
            text = {
                Text(
                    text = "Deseja remover '${target.description}' (${Formatters.formatCurrency(target.amount)}) do histórico financeiro?",
                    style = MaterialTheme.typography.bodyMedium.copy(color = TextSecondary)
                )
            },
            confirmButton = {
                AutovexGlassActionButton(
                    text = "EXCLUIR",
                    onClick = {
                        onDeleteManualExpense(target.id)
                        entryToDelete = null
                    },
                    accentColor = Color(0xFFFF5252),
                    isPrimary = true,
                    testTag = "btn_confirm_delete_expense"
                )
            },
            dismissButton = {
                AutovexGlassActionButton(
                    text = "CANCELAR",
                    onClick = { entryToDelete = null },
                    accentColor = TextMuted
                )
            }
        )
    }
    if (showCustomStartPicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.customStartMs,
            onDismiss = { showCustomStartPicker = false },
            onDateSelected = { selectedStart ->
                showCustomStartPicker = false
                onSetCustomDateRange(selectedStart, uiState.customEndMs)
            }
        )
    }

    if (showCustomEndPicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = uiState.customEndMs,
            onDismiss = { showCustomEndPicker = false },
            onDateSelected = { selectedEnd ->
                showCustomEndPicker = false
                onSetCustomDateRange(uiState.customStartMs, selectedEnd)
            }
        )
    }
}

@Composable
private fun FinancialTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AutovexRaisedButton(
        onClick = onClick,
        isSelected = selected,
        accentColor = accent,
        cutCornerSize = 6.dp,
        extrudeX = 3.dp,
        extrudeY = 4.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
        modifier = modifier,
        testTag = testTag
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (selected) TextPrimary else TextSecondary
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FinancialFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .defaultMinSize(minWidth = 48.dp, minHeight = 44.dp)
            .opticalLiquidGlassChip(isSelected = selected, accentColor = accent, cornerRadius = 14.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 11.5.sp,
                color = if (selected) TextPrimary else TextSecondary
            )
        )
    }
}

@Composable
private fun ManualExpenseCard(
    expense: FinancialEntryEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onTogglePaid: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val category = FinancialExpenseCategory.fromId(expense.category)
    val statusColor = if (expense.isPaid) StatusGreen else Color(0xFFFFB800)

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = !expense.isPaid,
        testTag = "expense_card_${expense.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = fuelTheme.primary.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, fuelTheme.primary.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = category.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        onClick = onTogglePaid,
                        color = statusColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (expense.isPaid) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (expense.isPaid) "PAGA" else "PENDENTE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
                Text(
                    text = Formatters.formatCurrency(expense.amount),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }

            Text(
                text = expense.description,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutovexInsetField(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    cutCornerSize = 5.dp,
                    accentColor = statusColor,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Column {
                        Text(
                            text = "Data: ${Formatters.formatShortDate(expense.timestamp)}" +
                                (expense.dueDate?.let { " • Venc.: ${Formatters.formatShortDate(it)}" } ?: ""),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextMuted)
                        )
                        if (expense.notes.isNotBlank()) {
                            Text(
                                text = expense.notes,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, color = TextSecondary)
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Edit,
                        contentDescription = "Editar",
                        onClick = onEdit,
                        tint = TextPrimary,
                        size = 40.dp,
                        testTag = "btn_edit_expense_${expense.id}"
                    )
                    AutovexGlassIconButton(
                        icon = Icons.Filled.Delete,
                        contentDescription = "Excluir",
                        onClick = onDelete,
                        tint = TextPrimary,
                        size = 40.dp,
                        testTag = "btn_delete_expense_${expense.id}"
                    )
                }
            }
        }
    }
}

@Composable
private fun FinancialExpenseEditorDialog(
    initialEntry: FinancialEntryEntity?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        category: FinancialExpenseCategory,
        description: String,
        amountRaw: String,
        timestampMs: Long,
        isPaid: Boolean,
        dueDateMs: Long?,
        notes: String
    ) -> Unit
) {
    var selectedCategory by remember(initialEntry) {
        mutableStateOf(
            initialEntry?.let { FinancialExpenseCategory.fromId(it.category) }
                ?: FinancialExpenseCategory.IPVA
        )
    }
    var description by remember(initialEntry) { mutableStateOf(initialEntry?.description ?: "") }
    var amountRaw by remember(initialEntry) {
        mutableStateOf(initialEntry?.amount?.let { Formatters.formatNumber(it, 2).replace(".", "") } ?: "")
    }
    var timestampMs by remember(initialEntry) {
        mutableStateOf(initialEntry?.timestamp ?: System.currentTimeMillis())
    }
    var isPaid by remember(initialEntry) { mutableStateOf(initialEntry?.isPaid ?: true) }
    var dueDateMs by remember(initialEntry) {
        mutableStateOf(initialEntry?.dueDate ?: (System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L))
    }
    var notes by remember(initialEntry) { mutableStateOf(initialEntry?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    val fuelTheme = LocalFuelVisualTheme.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = if (initialEntry == null) "NOVA DESPESA DO VEÍCULO" else "EDITAR DESPESA",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CATEGORIA",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted
                    )
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(FinancialExpenseCategory.entries) { cat ->
                        FinancialFilterChip(
                            label = cat.label,
                            selected = selectedCategory == cat,
                            accent = fuelTheme.primary,
                            testTag = "editor_cat_${cat.id.lowercase()}",
                            onClick = { selectedCategory = cat }
                        )
                    }
                }

                AutovexGlassTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descrição *") },
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_expense_description")
                )

                AutovexGlassTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it },
                    label = { Text("Valor (R$) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_expense_amount")
                )

                AutovexInsetField(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDatePicker = true },
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Data do lançamento", style = MaterialTheme.typography.labelSmall.copy(color = TextMuted))
                            Text(Formatters.formatShortDate(timestampMs), style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
                        }
                        Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar data do lançamento", tint = TextPrimary)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = isPaid,
                        onCheckedChange = { isPaid = it },
                        colors = CheckboxDefaults.colors(checkedColor = StatusGreen),
                        modifier = Modifier.testTag("checkbox_expense_paid")
                    )
                    Text("Despesa já paga", style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
                }

                if (!isPaid) {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showDueDatePicker = true },
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        accentColor = Color(0xFFFFB800),
                        hasAccentSeam = true,
                        contentPadding = PaddingValues(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Vencimento previsto", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary))
                                Text(Formatters.formatShortDate(dueDateMs), style = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary))
                            }
                            Icon(Icons.Filled.CalendarToday, contentDescription = "Selecionar vencimento previsto", tint = TextPrimary)
                        }
                    }
                }

                AutovexGlassTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (opcional)") },
                    maxLines = 2,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_expense_notes")
                )
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "SALVAR",
                enabled = !isSubmitting,
                isPrimary = true,
                accentColor = fuelTheme.primary,
                onClick = {
                    onConfirm(
                        selectedCategory,
                        description,
                        amountRaw,
                        timestampMs,
                        isPaid,
                        if (isPaid) null else dueDateMs,
                        notes
                    )
                },
                testTag = "btn_save_expense"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = onDismiss,
                accentColor = TextMuted
            )
        }
    )

    if (showDatePicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = timestampMs,
            onDismiss = { showDatePicker = false },
            onDateSelected = { picked ->
                timestampMs = picked
                showDatePicker = false
            }
        )
    }

    if (showDueDatePicker) {
        AutovexDatePickerDialog(
            initialTimestampMs = dueDateMs,
            onDismiss = { showDueDatePicker = false },
            onDateSelected = { picked ->
                dueDateMs = picked
                showDueDatePicker = false
            }
        )
    }
}

@Composable
private fun ReimbursableTollsOverviewPanel(
    summary: ReimbursableTollsSummary,
    onOpenTollModule: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexMetallicPanel(
        cutCornerSize = 10.dp,
        hasOrangeBottomGlow = false,
        testTag = "panel_financial_tolls_overview"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "PEDÁGIOS REEMBOLSÁVEIS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = TextPrimary
                        )
                    )
                }
                Surface(
                    color = StatusGreen.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(6.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StatusGreen.copy(alpha = 0.65f))
                ) {
                    Text(
                        text = "FORA DO R$/KM",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp)
            ) {
                Text(
                    text = "Acompanhamento isolado de extratos Veloe: valores pagos e reembolsáveis NÃO entram no Custo Real por Quilômetro nem nos gastos operacionais do veículo.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinancialTollKpiBox(
                    label = "PAGO",
                    value = Formatters.formatCurrency(summary.paidAmount),
                    accent = TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                FinancialTollKpiBox(
                    label = "REEMBOLSÁVEL",
                    value = Formatters.formatCurrency(summary.reimbursableAmount),
                    accent = fuelTheme.primary,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FinancialTollKpiBox(
                    label = "A REEMBOLSAR",
                    value = Formatters.formatCurrency(summary.pendingReimbursementAmount),
                    accent = Color(0xFFFFB800),
                    modifier = Modifier.weight(1f)
                )
                FinancialTollKpiBox(
                    label = "JÁ REEMBOLSADO",
                    value = Formatters.formatCurrency(summary.reimbursedAmount),
                    accent = StatusGreen,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "${summary.totalCount} passagem(ns) • ${Formatters.formatNumber(summary.reimbursedPercentByValue, 1)}% reembolsado • Total importado: ${Formatters.formatCurrency(summary.totalAmount)}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.5.sp,
                    color = TextMuted
                )
            )

            AutovexIndustrialButton(
                text = "ABRIR GESTÃO DE PEDÁGIOS",
                icon = Icons.Filled.ReceiptLong,
                type = IndustrialButtonType.STEEL_SECONDARY,
                onClick = onOpenTollModule,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_open_tolls_from_financial"
            )
        }
    }
}

@Composable
private fun FinancialTollKpiBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    AutovexInsetField(
        modifier = modifier,
        cutCornerSize = 6.dp,
        accentColor = accent,
        hasAccentSeam = true,
        contentPadding = PaddingValues(9.dp)
    ) {
        val valueFontSize = when {
            value.length >= 13 -> 11.sp
            value.length >= 10 -> 12.sp
            else -> 13.5.sp
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextMuted
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = valueFontSize,
                    color = TextPrimary
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FinancialTollEntryRow(
    entry: TollEntryEntity,
    onToggleReimbursed: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val isManual = entry.entryOrigin == "MANUAL"
    val originBadgeLabel = if (isManual) "MANUAL" else entry.batchCode.ifBlank { "VELOE" }
    val originBadgeColor = if (isManual) fuelTheme.highlight else fuelTheme.primary
    val reimburseColor = when {
        !entry.isReimbursable -> TextMuted
        entry.isReimbursed -> StatusGreen
        else -> Color(0xFFFFB800)
    }
    val reimburseLabel = when {
        !entry.isReimbursable -> "NÃO REEMB."
        entry.isReimbursed -> "REEMBOLSADO"
        else -> "A REEMBOLSAR"
    }

    AutovexMetallicPanel(
        cutCornerSize = 8.dp,
        hasOrangeBottomGlow = false,
        testTag = "financial_toll_row_${entry.id}"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = originBadgeColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, originBadgeColor.copy(alpha = 0.60f))
                    ) {
                        Text(
                            text = originBadgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.5.sp,
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            ),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Surface(
                        onClick = onToggleReimbursed,
                        enabled = entry.isReimbursable,
                        color = reimburseColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, reimburseColor.copy(alpha = 0.60f)),
                        modifier = Modifier.testTag("btn_toggle_toll_reimbursed_${entry.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (entry.isReimbursed) Icons.Filled.CheckCircle else Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = TextPrimary,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = reimburseLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                            )
                        }
                    }
                }
                Text(
                    text = Formatters.formatCurrency(entry.amount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }

            Text(
                text = entry.concessionaire,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary
                )
            )

            val reimbursedSuffix = if (entry.isReimbursable && entry.isReimbursed) {
                entry.reimbursedAt?.let { " • Reemb. em ${Formatters.formatDate(it)}" } ?: " • Reemb.: data não registrada"
            } else {
                ""
            }
            val detailsParts = listOfNotNull(
                "${entry.dateText} ${entry.timeText}",
                entry.highway.takeIf { it.isNotBlank() && it != "Não informada" },
                entry.plaza.takeIf { it.isNotBlank() },
                entry.paymentMethod.takeIf { isManual && it.isNotBlank() },
                entry.municipality.takeIf { it.isNotBlank() && it != "Não informado" }
            ).joinToString(" • ")
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 5.dp,
                accentColor = reimburseColor,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "$detailsParts$reimbursedSuffix",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        color = TextSecondary
                    )
                )
            }
        }
    }
}

