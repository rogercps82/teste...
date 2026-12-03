package com.example.features.maintenance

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import com.example.ui.components.AutovexDatePickerDialog
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AutovexColors
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanConfigDialog(
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onNameChanged: (String) -> Unit,
    onCriterionChanged: (MaintenanceCriterion) -> Unit,
    onIntervalKmChanged: (String) -> Unit,
    onIntervalDaysChanged: (String) -> Unit,
    onWarningKmChanged: (String) -> Unit,
    onWarningDaysChanged: (String) -> Unit,
    onLastKmChanged: (String) -> Unit,
    onLastDateChanged: (Long?) -> Unit,
    onNextDueKmChanged: (String) -> Unit,
    onNextDueDateChanged: (Long?) -> Unit,
    onNotesChanged: (String) -> Unit,
    onSave: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val isCustom = uiState.isCreatingCustomPlan || (uiState.editingPlan?.isCustom == true)
    val tracksKm = uiState.planCriterion == MaintenanceCriterion.KM ||
        uiState.planCriterion == MaintenanceCriterion.BOTH
    val tracksDate = uiState.planCriterion == MaintenanceCriterion.DATE ||
        uiState.planCriterion == MaintenanceCriterion.BOTH

    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = if (uiState.isCreatingCustomPlan) "NOVO SERVIÇO PREVENTIVO" else "CONFIGURAR MANUTENÇÃO",
        icon = Icons.Filled.Build,
        confirmText = "SALVAR PLANO",
        onConfirm = onSave,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting && uiState.planName.isNotBlank(),
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_plan_config",
        confirmButtonTestTag = "btn_save_maintenance_plan",
        dismissButtonTestTag = "btn_cancel_maintenance_plan"
    ) {
        AutovexGlassTextField(
            value = uiState.planName,
            onValueChange = onNameChanged,
            enabled = isCustom,
            label = { Text("Nome do Serviço / Componente") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_plan_name")
        )

        Text(
            text = "Critério de Vencimento",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary
            )
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MaintenanceCriterion.entries.forEach { criterion ->
                val selected = uiState.planCriterion == criterion
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("criterion_chip_${criterion.id.lowercase()}")
                        .opticalLiquidGlassChip(
                            isSelected = selected,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 10.dp
                        )
                        .clickable { onCriterionChanged(criterion) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = criterion.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    )
                }
            }
        }

        if (tracksKm) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexGlassTextField(
                    value = uiState.planIntervalKmStr,
                    onValueChange = onIntervalKmChanged,
                    label = { Text("Intervalo (km)") },
                    placeholder = { Text("Ex: 10000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_plan_interval_km")
                )
                AutovexGlassTextField(
                    value = uiState.planWarningKmStr,
                    onValueChange = onWarningKmChanged,
                    label = { Text("Aviso antes (km)") },
                    placeholder = { Text("Ex: 500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexGlassTextField(
                    value = uiState.planLastKmStr,
                    onValueChange = onLastKmChanged,
                    label = { Text("Última Troca (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                AutovexGlassTextField(
                    value = uiState.planNextDueKmStr,
                    onValueChange = onNextDueKmChanged,
                    label = { Text("Próxima Troca (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_plan_next_km")
                )
            }
        }

        if (tracksDate) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexGlassTextField(
                    value = uiState.planIntervalDaysStr,
                    onValueChange = onIntervalDaysChanged,
                    label = { Text("Intervalo (dias)") },
                    placeholder = { Text("Ex: 180") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_plan_interval_days")
                )
                AutovexGlassTextField(
                    value = uiState.planWarningDaysStr,
                    onValueChange = onWarningDaysChanged,
                    label = { Text("Aviso antes (dias)") },
                    placeholder = { Text("Ex: 7") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            DateSelectorRow(
                label = "Última Manutenção (Opcional)",
                dateMillis = uiState.planLastDateMs,
                onDateSelected = { onLastDateChanged(it) },
                onClear = { onLastDateChanged(null) }
            )

            DateSelectorRow(
                label = "Próximo Vencimento (Data)",
                dateMillis = uiState.planNextDueDateMs,
                onDateSelected = { onNextDueDateChanged(it) },
                onClear = { onNextDueDateChanged(null) }
            )
        }

        AutovexGlassTextField(
            value = uiState.planNotes,
            onValueChange = onNotesChanged,
            label = { Text("Observações / Especificação (Opcional)") },
            placeholder = { Text("Ex: Óleo 5W30 sintético API SP") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_plan_notes")
        )

        if (uiState.planFormError != null) {
            Text(
                text = uiState.planFormError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("plan_form_error_text")
            )
        }
    }
}

@Composable
fun ConfirmCompletionDialog(
    plan: MaintenancePlanEntity,
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onDateChanged: (Long) -> Unit,
    onKmChanged: (String) -> Unit,
    onPaidValueChanged: (String) -> Unit,
    onWorkshopChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onIsCorrectiveChanged: (Boolean) -> Unit,
    onConfirm: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = "CONFIRMAR MANUTENÇÃO",
        subtitle = plan.name,
        icon = Icons.Filled.CheckCircle,
        confirmText = "CONFIRMAR",
        onConfirm = onConfirm,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting && uiState.confirmKmStr.isNotBlank(),
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_confirm_completion",
        confirmButtonTestTag = "btn_confirm_completion_save",
        dismissButtonTestTag = "btn_cancel_completion_save"
    ) {
        DateSelectorRow(
            label = "Data da Realização",
            dateMillis = uiState.confirmDateMs,
            onDateSelected = onDateChanged
        )

        AutovexGlassTextField(
            value = uiState.confirmKmStr,
            onValueChange = onKmChanged,
            label = { Text("Quilometragem Realizada (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_confirm_km")
        )

        AutovexGlassTextField(
            value = uiState.confirmPaidValueStr,
            onValueChange = onPaidValueChanged,
            label = { Text("Valor Pago (R$) — Opcional") },
            placeholder = { Text("Ex: 280.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_confirm_value")
        )

        AutovexGlassTextField(
            value = uiState.confirmWorkshop,
            onValueChange = onWorkshopChanged,
            label = { Text("Oficina / Local (Opcional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_confirm_workshop")
        )

        AutovexGlassTextField(
            value = uiState.confirmNotes,
            onValueChange = onNotesChanged,
            label = { Text("Observações (Opcional)") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_confirm_notes")
        )

        CorrectiveMaintenanceCheckboxRow(
            checked = uiState.confirmIsCorrective,
            onCheckedChange = onIsCorrectiveChanged,
            testTag = "chk_confirm_is_corrective"
        )

        if (uiState.confirmError != null) {
            Text(
                text = uiState.confirmError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("confirm_completion_error_text")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkConfirmCompletionDialog(
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onTogglePlan: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onSelectDue: () -> Unit,
    onSelectConfigured: () -> Unit,
    onClearSelection: () -> Unit,
    onDateChanged: (Long) -> Unit,
    onKmChanged: (String) -> Unit,
    onPaidValueChanged: (String) -> Unit,
    onWorkshopChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onIsCorrectiveChanged: (Boolean) -> Unit,
    onConfirm: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val snapshots = uiState.planSnapshots
    val selectedCount = uiState.bulkSelectedPlanIds.size
    val allSelected = snapshots.isNotEmpty() && selectedCount == snapshots.size
    val dueCount = snapshots.count {
        it.status == MaintenanceDueStatus.OVERDUE || it.status == MaintenanceDueStatus.UPCOMING
    }
    val configuredCount = snapshots.count {
        MaintenanceCriterion.fromId(it.plan.criterion) != MaintenanceCriterion.NONE
    }

    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = "MARCAR REALIZADA EM LOTE",
        icon = Icons.Filled.CheckCircle,
        confirmText = "CONFIRMAR ($selectedCount)",
        onConfirm = onConfirm,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting && selectedCount > 0 && uiState.bulkConfirmKmStr.isNotBlank(),
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_bulk_confirm_maintenance",
        confirmButtonTestTag = "btn_bulk_confirm_save",
        dismissButtonTestTag = "btn_bulk_confirm_cancel"
    ) {
        Text(
            text = "Todos os itens já vêm marcados para revisão completa. Desmarque apenas o que não foi feito.",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = TextSecondary
            )
        )

        Text(
            text = "ITENS SELECIONADOS ($selectedCount/${snapshots.size})",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("bulk_chip_all")
                    .opticalLiquidGlassChip(
                        isSelected = allSelected,
                        accentColor = fuelTheme.primary,
                        cornerRadius = 10.dp
                    )
                    .clickable { onSelectAll() }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Todos (${snapshots.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (allSelected) TextPrimary else TextSecondary
                    )
                )
            }

            if (dueCount > 0) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bulk_chip_due")
                        .opticalLiquidGlassChip(
                            isSelected = false,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 10.dp
                        )
                        .clickable { onSelectDue() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Venc./Próx. ($dueCount)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
            }

            if (configuredCount > 0 && configuredCount < snapshots.size) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bulk_chip_configured")
                        .opticalLiquidGlassChip(
                            isSelected = false,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 10.dp
                        )
                        .clickable { onSelectConfigured() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Configurados ($configuredCount)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                }
            }

            if (selectedCount > 0) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bulk_chip_clear")
                        .opticalLiquidGlassChip(
                            isSelected = false,
                            accentColor = Color.White,
                            cornerRadius = 10.dp
                        )
                        .clickable { onClearSelection() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Limpar",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextSecondary
                        )
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            snapshots.forEach { snapshot ->
                val plan = snapshot.plan
                val isChecked = uiState.bulkSelectedPlanIds.contains(plan.id)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("bulk_plan_row_${plan.itemKey}")
                        .clip(CutCornerShape(8.dp))
                        .background(
                            if (isChecked) fuelTheme.primary.copy(alpha = 0.22f)
                            else AutovexColors.SurfaceInset
                        )
                        .border(
                            1.dp,
                            if (isChecked) fuelTheme.highlight else AutovexColors.BorderSubtle,
                            CutCornerShape(8.dp)
                        )
                        .clickable { onTogglePlan(plan.id) }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isChecked,
                        onCheckedChange = { onTogglePlan(plan.id) },
                        colors = CheckboxDefaults.colors(
                            checkedColor = fuelTheme.primary,
                            uncheckedColor = TextSecondary,
                            checkmarkColor = Color(0xFF071222)
                        )
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan.name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = snapshot.status.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }
        }

        DateSelectorRow(
            label = "Data da Realização",
            dateMillis = uiState.bulkConfirmDateMs,
            onDateSelected = onDateChanged
        )

        AutovexGlassTextField(
            value = uiState.bulkConfirmKmStr,
            onValueChange = onKmChanged,
            label = { Text("Quilometragem Realizada (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_bulk_confirm_km")
        )

        AutovexGlassTextField(
            value = uiState.bulkConfirmPaidValueStr,
            onValueChange = onPaidValueChanged,
            label = { Text("Valor Total Pago (R$) — Opcional") },
            placeholder = { Text("Ex: 850.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_bulk_confirm_value")
        )

        if (selectedCount > 1 && uiState.bulkConfirmPaidValueStr.isNotBlank()) {
            Text(
                text = "O valor total informado será rateado igualmente entre os $selectedCount itens selecionados para manter o total financeiro exato.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    fontSize = 10.5.sp,
                    color = TextSecondary
                )
            )
        }

        AutovexGlassTextField(
            value = uiState.bulkConfirmWorkshop,
            onValueChange = onWorkshopChanged,
            label = { Text("Oficina / Local (Opcional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_bulk_confirm_workshop")
        )

        AutovexGlassTextField(
            value = uiState.bulkConfirmNotes,
            onValueChange = onNotesChanged,
            label = { Text("Observações (Opcional)") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_bulk_confirm_notes")
        )

        CorrectiveMaintenanceCheckboxRow(
            checked = uiState.bulkConfirmIsCorrective,
            onCheckedChange = onIsCorrectiveChanged,
            testTag = "chk_bulk_confirm_is_corrective"
        )

        if (uiState.bulkConfirmError != null) {
            Text(
                text = uiState.bulkConfirmError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("bulk_confirm_error_text")
            )
        }
    }
}

@Composable
fun EditHistoryDialog(
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onDateChanged: (Long) -> Unit,
    onKmChanged: (String) -> Unit,
    onCostChanged: (String) -> Unit,
    onWorkshopChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onIsCorrectiveChanged: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = "EDITAR SERVIÇO REALIZADO",
        icon = Icons.Filled.Edit,
        confirmText = "ATUALIZAR",
        onConfirm = onSave,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting,
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_edit_maintenance_history",
        confirmButtonTestTag = "btn_save_history_edit",
        dismissButtonTestTag = "btn_cancel_history_edit"
    ) {
        AutovexGlassTextField(
            value = uiState.editHistoryTitle,
            onValueChange = onTitleChanged,
            label = { Text("Serviço") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_history_title_input")
        )

        DateSelectorRow(
            label = "Data da Realização",
            dateMillis = uiState.editHistoryDateMs,
            onDateSelected = onDateChanged
        )

        AutovexGlassTextField(
            value = uiState.editHistoryKmStr,
            onValueChange = onKmChanged,
            label = { Text("Quilometragem (km)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_history_km_input")
        )

        AutovexGlassTextField(
            value = uiState.editHistoryCostStr,
            onValueChange = onCostChanged,
            label = { Text("Valor Pago (R$)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_history_cost_input")
        )

        AutovexGlassTextField(
            value = uiState.editHistoryWorkshop,
            onValueChange = onWorkshopChanged,
            label = { Text("Oficina") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_history_workshop_input")
        )

        AutovexGlassTextField(
            value = uiState.editHistoryNotes,
            onValueChange = onNotesChanged,
            label = { Text("Observações") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_history_notes_input")
        )

        CorrectiveMaintenanceCheckboxRow(
            checked = uiState.editHistoryIsCorrective,
            onCheckedChange = onIsCorrectiveChanged,
            testTag = "chk_edit_history_is_corrective"
        )

        if (uiState.editHistoryError != null) {
            Text(
                text = uiState.editHistoryError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("edit_history_error_text")
            )
        }
    }
}

@Composable
fun AddAdditionalMaintenanceDialog(
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onDateChanged: (Long) -> Unit,
    onKmChanged: (String) -> Unit,
    onPaidValueChanged: (String) -> Unit,
    onWorkshopChanged: (String) -> Unit,
    onNotesChanged: (String) -> Unit,
    onIsCorrectiveChanged: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = "MANUTENÇÃO ADICIONAL",
        icon = Icons.Filled.Add,
        confirmText = "REGISTRAR",
        onConfirm = onSave,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting && uiState.additionalTitle.isNotBlank() && uiState.additionalKmStr.isNotBlank(),
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_add_additional_maintenance",
        confirmButtonTestTag = "btn_save_additional_maintenance",
        dismissButtonTestTag = "btn_cancel_additional_maintenance"
    ) {
        Text(
            text = "Registre um serviço realizado fora do plano preventivo (ex.: reparo emergencial, troca corretiva ou ajuste avulso).",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = TextSecondary
            )
        )

        AutovexGlassTextField(
            value = uiState.additionalTitle,
            onValueChange = onTitleChanged,
            label = { Text("Serviço / Reparo Realizado *") },
            placeholder = { Text("Ex: Troca de bobina de ignição") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_additional_title")
        )

        DateSelectorRow(
            label = "Data da Realização",
            dateMillis = uiState.additionalDateMs,
            onDateSelected = onDateChanged
        )

        AutovexGlassTextField(
            value = uiState.additionalKmStr,
            onValueChange = onKmChanged,
            label = { Text("Quilometragem Realizada (km) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_additional_km")
        )

        AutovexGlassTextField(
            value = uiState.additionalPaidValueStr,
            onValueChange = onPaidValueChanged,
            label = { Text("Valor Pago (R$) — Opcional") },
            placeholder = { Text("Ex: 420.00") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_additional_value")
        )

        AutovexGlassTextField(
            value = uiState.additionalWorkshop,
            onValueChange = onWorkshopChanged,
            label = { Text("Oficina / Local (Opcional)") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_additional_workshop")
        )

        AutovexGlassTextField(
            value = uiState.additionalNotes,
            onValueChange = onNotesChanged,
            label = { Text("Observações (Opcional)") },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_additional_notes")
        )

        CorrectiveMaintenanceCheckboxRow(
            checked = uiState.additionalIsCorrective,
            onCheckedChange = onIsCorrectiveChanged,
            testTag = "chk_additional_is_corrective"
        )

        if (uiState.additionalError != null) {
            Text(
                text = uiState.additionalError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("additional_maintenance_error_text")
            )
        }
    }
}

@Composable
private fun CorrectiveMaintenanceCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val bgColor = if (checked) {
        com.example.ui.theme.AutovexColors.CorrectiveSurface
    } else {
        com.example.ui.theme.AutovexColors.CorrectiveSurfaceSoft.copy(alpha = 0.88f)
    }
    val borderColor = if (checked) {
        com.example.ui.theme.AutovexColors.CorrectiveText.copy(alpha = 0.72f)
    } else {
        com.example.ui.theme.AutovexColors.CorrectiveBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = com.example.ui.theme.AutovexColors.CorrectiveText,
                uncheckedColor = com.example.ui.theme.AutovexColors.CorrectiveText,
                checkmarkColor = Color.White
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Manutenção corretiva",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Black,
                    color = com.example.ui.theme.AutovexColors.CorrectiveText,
                    shadow = null
                )
            )
            Text(
                text = "Marque quando for reparo corretivo ou falha não programada",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = com.example.ui.theme.AutovexColors.CorrectiveSubtext,
                    shadow = null
                )
            )
        }
    }
}

@Composable
fun DeleteConfirmAlertDialog(
    title: String,
    message: String,
    isSubmitting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = title,
        icon = Icons.Filled.Delete,
        message = message,
        confirmText = "EXCLUIR",
        onConfirm = onConfirm,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !isSubmitting,
        confirmLoading = isSubmitting,
        dismissEnabled = !isSubmitting,
        dismissOnBackPress = !isSubmitting,
        dismissOnClickOutside = !isSubmitting,
        accentColor = fuelTheme.primary,
        confirmAccentColor = Color(0xFFFF5252),
        testTag = "dialog_maintenance_delete_confirm"
    )
}

@Composable
internal fun DateSelectorRow(
    label: String,
    dateMillis: Long?,
    onDateSelected: (Long) -> Unit,
    onClear: (() -> Unit)? = null
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var showDatePicker by remember { mutableStateOf(false) }
    val displayText = dateMillis?.let { Formatters.formatShortDate(it) } ?: "Não selecionada"

    if (showDatePicker) {
        val initialMs = dateMillis ?: Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        AutovexDatePickerDialog(
            initialTimestampMs = initialMs,
            onDismiss = { showDatePicker = false },
            onDateSelected = { pickedMs ->
                val chosen = Calendar.getInstance().apply {
                    timeInMillis = pickedMs
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                showDatePicker = false
                onDateSelected(chosen.timeInMillis)
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AutovexInsetField(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showDatePicker = true },
                cutCornerSize = 0.dp,
                cornerRadius = 6.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = false,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarToday,
                        contentDescription = "Selecionar data",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = displayText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = OrbitronFontFamily,
                            fontFeatureSettings = "tnum",
                            color = TextPrimary
                        )
                    )
                }
            }

            if (onClear != null && dateMillis != null) {
                Spacer(modifier = Modifier.width(6.dp))
                AutovexGlassActionButton(
                    text = "LIMPAR",
                    onClick = onClear,
                    accentColor = Color.White,
                    minHeight = 44.dp
                )
            }
        }
    }
}

@Composable
private fun maintenanceFieldColors(): androidx.compose.material3.TextFieldColors {
    val fuelTheme = LocalFuelVisualTheme.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = fuelTheme.primary,
        unfocusedBorderColor = Color(0x45FFFFFF),
        disabledBorderColor = Color(0x22FFFFFF),
        focusedContainerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.10f, alpha = 0.44f),
        unfocusedContainerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.08f, alpha = 0.38f),
        disabledContainerColor = blendDarkCrystalTint(fuelTheme.primary, mix = 0.06f, alpha = 0.28f),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        disabledTextColor = TextMuted,
        focusedLabelColor = TextPrimary,
        unfocusedLabelColor = TextSecondary
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CopyConfigDialog(
    uiState: MaintenanceUiState,
    onDismiss: () -> Unit,
    onSelectSourcePlan: (MaintenancePlanEntity) -> Unit,
    onCriterionChanged: (MaintenanceCriterion) -> Unit,
    onIntervalKmChanged: (String) -> Unit,
    onIntervalDaysChanged: (String) -> Unit,
    onWarningKmChanged: (String) -> Unit,
    onWarningDaysChanged: (String) -> Unit,
    onToggleTargetPlan: (Long) -> Unit,
    onRequestApply: () -> Unit,
    onConfirmOverwrite: () -> Unit,
    onDismissOverwrite: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val allPlans = uiState.planSnapshots.map { it.plan }
    val configuredSources = allPlans.filter { MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE }
    val sourcePlan = uiState.copySourcePlan
    val destinationPlans = allPlans.filter { it.id != sourcePlan?.id }
    val tracksKm = uiState.copyCriterion == MaintenanceCriterion.KM || uiState.copyCriterion == MaintenanceCriterion.BOTH
    val tracksDate = uiState.copyCriterion == MaintenanceCriterion.DATE || uiState.copyCriterion == MaintenanceCriterion.BOTH

    AutovexDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = "COPIAR CONFIGURAÇÃO PREVENTIVA",
        icon = Icons.Filled.Build,
        confirmText = "COPIAR REGRA",
        onConfirm = onRequestApply,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        confirmEnabled = !uiState.isSubmitting && uiState.copySelectedTargetIds.isNotEmpty(),
        confirmLoading = uiState.isSubmitting,
        dismissEnabled = !uiState.isSubmitting,
        dismissOnBackPress = !uiState.isSubmitting,
        dismissOnClickOutside = !uiState.isSubmitting,
        accentColor = fuelTheme.primary,
        testTag = "dialog_copy_config",
        confirmButtonTestTag = "btn_apply_copy_config",
        dismissButtonTestTag = "btn_cancel_copy_config"
    ) {
        Text(
            text = "Copia apenas critério, intervalos e avisos antecipados. Históricos e datas da última troca nunca são copiados.",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                fontSize = 11.5.sp,
                color = TextSecondary
            )
        )

        Text(
            text = "1. ITEM DE ORIGEM",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            configuredSources.forEach { src ->
                val selected = src.id == sourcePlan?.id
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("copy_source_chip_${src.itemKey}")
                        .opticalLiquidGlassChip(
                            isSelected = selected,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 10.dp
                        )
                        .clickable { onSelectSourcePlan(src) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = src.name,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    )
                }
            }
        }

        Text(
            text = "2. CRITÉRIO E INTERVALOS A COPIAR",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                MaintenanceCriterion.KM,
                MaintenanceCriterion.DATE,
                MaintenanceCriterion.BOTH
            ).forEach { criterion ->
                val selected = uiState.copyCriterion == criterion
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("copy_criterion_chip_${criterion.id.lowercase()}")
                        .opticalLiquidGlassChip(
                            isSelected = selected,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 10.dp
                        )
                        .clickable { onCriterionChanged(criterion) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = criterion.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    )
                }
            }
        }

        if (tracksKm) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexGlassTextField(
                    value = uiState.copyIntervalKmStr,
                    onValueChange = onIntervalKmChanged,
                    label = { Text("Intervalo (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_copy_interval_km")
                )
                AutovexGlassTextField(
                    value = uiState.copyWarningKmStr,
                    onValueChange = onWarningKmChanged,
                    label = { Text("Aviso antes (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (tracksDate) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AutovexGlassTextField(
                    value = uiState.copyIntervalDaysStr,
                    onValueChange = onIntervalDaysChanged,
                    label = { Text("Intervalo (dias)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_copy_interval_days")
                )
                AutovexGlassTextField(
                    value = uiState.copyWarningDaysStr,
                    onValueChange = onWarningDaysChanged,
                    label = { Text("Aviso antes (dias)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Text(
            text = "3. ITENS DE DESTINO (${uiState.copySelectedTargetIds.size} selecionado(s))",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            destinationPlans.forEach { target ->
                val isChecked = uiState.copySelectedTargetIds.contains(target.id)
                val alreadyConfigured = MaintenanceCriterion.fromId(target.criterion) != MaintenanceCriterion.NONE
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("copy_target_row_${target.itemKey}")
                        .clip(CutCornerShape(8.dp))
                        .background(
                            if (isChecked) fuelTheme.primary.copy(alpha = 0.22f)
                            else AutovexColors.SurfaceInset
                        )
                        .border(
                            1.dp,
                            if (isChecked) fuelTheme.highlight else AutovexColors.BorderSubtle,
                            CutCornerShape(8.dp)
                        )
                        .clickable { onToggleTargetPlan(target.id) }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = target.name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = if (alreadyConfigured) {
                                "Já configurado (${MaintenanceCriterion.fromId(target.criterion).label})"
                            } else {
                                "Sem configuração"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                color = if (alreadyConfigured) TextSecondary else TextMuted
                            )
                        )
                    }
                    Text(
                        text = if (isChecked) "SELECIONADO" else "MARCAR",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (isChecked) TextPrimary else TextMuted
                        )
                    )
                }
            }
        }

        if (uiState.copyConfigError != null) {
            Text(
                text = uiState.copyConfigError,
                color = Color(0xFFFF6B7A),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.testTag("copy_config_error_text")
            )
        }
    }

    if (uiState.showCopyOverwriteConfirm) {
        val overwrittenNames = uiState.planSnapshots
            .map { it.plan }
            .filter {
                uiState.copySelectedTargetIds.contains(it.id) &&
                    MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE
            }
            .joinToString(", ") { it.name }

        AutovexDialog(
            onDismissRequest = { if (!uiState.isSubmitting) onDismissOverwrite() },
            title = "SOBRESCREVER CONFIGURAÇÕES?",
            icon = Icons.Filled.Warning,
            message = "Os seguintes itens já possuem regras configuradas e serão atualizados: $overwrittenNames.\n\nO histórico de serviços realizados e a última manutenção de cada item serão preservados.",
            confirmText = "SOBRESCREVER",
            onConfirm = onConfirmOverwrite,
            dismissText = "VOLTAR",
            onDismiss = onDismissOverwrite,
            confirmEnabled = !uiState.isSubmitting,
            confirmLoading = uiState.isSubmitting,
            dismissEnabled = !uiState.isSubmitting,
            dismissOnBackPress = !uiState.isSubmitting,
            dismissOnClickOutside = !uiState.isSubmitting,
            accentColor = fuelTheme.primary,
            testTag = "dialog_copy_overwrite_confirm",
            confirmButtonTestTag = "btn_confirm_copy_overwrite"
        )
    }
}

