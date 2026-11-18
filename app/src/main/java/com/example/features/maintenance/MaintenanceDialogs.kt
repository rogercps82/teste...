package com.example.features.maintenance

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.IndustrialButtonType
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
    val isCustom = uiState.isCreatingCustomPlan || (uiState.editingPlan?.isCustom == true)
    val tracksKm = uiState.planCriterion == MaintenanceCriterion.KM ||
        uiState.planCriterion == MaintenanceCriterion.BOTH
    val tracksDate = uiState.planCriterion == MaintenanceCriterion.DATE ||
        uiState.planCriterion == MaintenanceCriterion.BOTH

    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        title = {
            Text(
                text = if (uiState.isCreatingCustomPlan) "NOVO SERVIÇO PREVENTIVO" else "CONFIGURAR MANUTENÇÃO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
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
                OutlinedTextField(
                    value = uiState.planName,
                    onValueChange = onNameChanged,
                    enabled = isCustom,
                    label = { Text("Nome do Serviço / Componente") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_plan_name")
                )

                Text(
                    text = "Critério de Vencimento",
                    style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC4D2E1))
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MaintenanceCriterion.entries.forEach { criterion ->
                        val selected = uiState.planCriterion == criterion
                        Box(
                            modifier = Modifier
                                .testTag("criterion_chip_${criterion.id.lowercase()}")
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFFFF6600) else Color(0xFF1B2330))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFFFFB300) else Color(0xFF384656),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onCriterionChanged(criterion) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = criterion.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color.White else Color(0xFF9EADBD)
                                )
                            )
                        }
                    }
                }

                if (tracksKm) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.planIntervalKmStr,
                            onValueChange = onIntervalKmChanged,
                            label = { Text("Intervalo (km)") },
                            placeholder = { Text("Ex: 10000") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_plan_interval_km")
                        )
                        OutlinedTextField(
                            value = uiState.planWarningKmStr,
                            onValueChange = onWarningKmChanged,
                            label = { Text("Aviso antes (km)") },
                            placeholder = { Text("Ex: 500") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.planLastKmStr,
                            onValueChange = onLastKmChanged,
                            label = { Text("Última Troca (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = uiState.planNextDueKmStr,
                            onValueChange = onNextDueKmChanged,
                            label = { Text("Próxima Troca (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_plan_next_km")
                        )
                    }
                }

                if (tracksDate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.planIntervalDaysStr,
                            onValueChange = onIntervalDaysChanged,
                            label = { Text("Intervalo (dias)") },
                            placeholder = { Text("Ex: 180") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_plan_interval_days")
                        )
                        OutlinedTextField(
                            value = uiState.planWarningDaysStr,
                            onValueChange = onWarningDaysChanged,
                            label = { Text("Aviso antes (dias)") },
                            placeholder = { Text("Ex: 7") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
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

                OutlinedTextField(
                    value = uiState.planNotes,
                    onValueChange = onNotesChanged,
                    label = { Text("Observações / Especificação (Opcional)") },
                    placeholder = { Text("Ex: Óleo 5W30 sintético API SP") },
                    maxLines = 2,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (uiState.planFormError != null) {
                    Text(
                        text = uiState.planFormError,
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "SALVAR PLANO",
                icon = Icons.Filled.CheckCircle,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !uiState.isSubmitting && uiState.planName.isNotBlank(),
                isLoading = uiState.isSubmitting,
                onClick = onSave,
                height = 44.dp,
                testTag = "btn_save_maintenance_plan"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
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
    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        title = {
            Text(
                text = "CONFIRMAR MANUTENÇÃO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF)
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
                    text = plan.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF2F6FA)
                    )
                )

                DateSelectorRow(
                    label = "Data da Realização",
                    dateMillis = uiState.confirmDateMs,
                    onDateSelected = onDateChanged
                )

                OutlinedTextField(
                    value = uiState.confirmKmStr,
                    onValueChange = onKmChanged,
                    label = { Text("Quilometragem Realizada (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_confirm_km")
                )

                OutlinedTextField(
                    value = uiState.confirmPaidValueStr,
                    onValueChange = onPaidValueChanged,
                    label = { Text("Valor Pago (R$) — Opcional") },
                    placeholder = { Text("Ex: 280.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_confirm_value")
                )

                OutlinedTextField(
                    value = uiState.confirmWorkshop,
                    onValueChange = onWorkshopChanged,
                    label = { Text("Oficina / Local (Opcional)") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = uiState.confirmNotes,
                    onValueChange = onNotesChanged,
                    label = { Text("Observações (Opcional)") },
                    maxLines = 2,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                CorrectiveMaintenanceCheckboxRow(
                    checked = uiState.confirmIsCorrective,
                    onCheckedChange = onIsCorrectiveChanged,
                    testTag = "chk_confirm_is_corrective"
                )

                if (uiState.confirmError != null) {
                    Text(
                        text = uiState.confirmError,
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "CONFIRMAR",
                icon = Icons.Filled.CheckCircle,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !uiState.isSubmitting && uiState.confirmKmStr.isNotBlank(),
                isLoading = uiState.isSubmitting,
                onClick = onConfirm,
                height = 44.dp,
                testTag = "btn_confirm_completion_save"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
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
    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        title = {
            Text(
                text = "EDITAR SERVIÇO REALIZADO",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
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
                OutlinedTextField(
                    value = uiState.editHistoryTitle,
                    onValueChange = onTitleChanged,
                    label = { Text("Serviço") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_history_title_input")
                )

                DateSelectorRow(
                    label = "Data da Realização",
                    dateMillis = uiState.editHistoryDateMs,
                    onDateSelected = onDateChanged
                )

                OutlinedTextField(
                    value = uiState.editHistoryKmStr,
                    onValueChange = onKmChanged,
                    label = { Text("Quilometragem (km)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_history_km_input")
                )

                OutlinedTextField(
                    value = uiState.editHistoryCostStr,
                    onValueChange = onCostChanged,
                    label = { Text("Valor Pago (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_history_cost_input")
                )

                OutlinedTextField(
                    value = uiState.editHistoryWorkshop,
                    onValueChange = onWorkshopChanged,
                    label = { Text("Oficina") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_history_workshop_input")
                )

                OutlinedTextField(
                    value = uiState.editHistoryNotes,
                    onValueChange = onNotesChanged,
                    label = { Text("Observações") },
                    maxLines = 2,
                    colors = maintenanceFieldColors(),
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
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "ATUALIZAR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !uiState.isSubmitting,
                isLoading = uiState.isSubmitting,
                onClick = onSave,
                height = 44.dp,
                testTag = "btn_save_history_edit"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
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
    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        modifier = Modifier.testTag("dialog_add_additional_maintenance"),
        title = {
            Text(
                text = "MANUTENÇÃO ADICIONAL",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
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
                    text = "Registre um serviço realizado fora do plano preventivo (ex.: reparo emergencial, troca corretiva ou ajuste avulso).",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        color = Color(0xFF9EADBD)
                    )
                )

                OutlinedTextField(
                    value = uiState.additionalTitle,
                    onValueChange = onTitleChanged,
                    label = { Text("Serviço / Reparo Realizado *") },
                    placeholder = { Text("Ex: Troca de bobina de ignição") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_additional_title")
                )

                DateSelectorRow(
                    label = "Data da Realização",
                    dateMillis = uiState.additionalDateMs,
                    onDateSelected = onDateChanged
                )

                OutlinedTextField(
                    value = uiState.additionalKmStr,
                    onValueChange = onKmChanged,
                    label = { Text("Quilometragem Realizada (km) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_additional_km")
                )

                OutlinedTextField(
                    value = uiState.additionalPaidValueStr,
                    onValueChange = onPaidValueChanged,
                    label = { Text("Valor Pago (R$) — Opcional") },
                    placeholder = { Text("Ex: 420.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_additional_value")
                )

                OutlinedTextField(
                    value = uiState.additionalWorkshop,
                    onValueChange = onWorkshopChanged,
                    label = { Text("Oficina / Local (Opcional)") },
                    singleLine = true,
                    colors = maintenanceFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_additional_workshop")
                )

                OutlinedTextField(
                    value = uiState.additionalNotes,
                    onValueChange = onNotesChanged,
                    label = { Text("Observações (Opcional)") },
                    maxLines = 2,
                    colors = maintenanceFieldColors(),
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
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "REGISTRAR",
                icon = Icons.Filled.CheckCircle,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !uiState.isSubmitting && uiState.additionalTitle.isNotBlank() && uiState.additionalKmStr.isNotBlank(),
                isLoading = uiState.isSubmitting,
                onClick = onSave,
                height = 44.dp,
                testTag = "btn_save_additional_maintenance"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun CorrectiveMaintenanceCheckboxRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (checked) Color(0xFFFF5252).copy(alpha = 0.14f) else Color(0xFF10151E))
            .border(
                1.dp,
                if (checked) Color(0xFFFF5252) else Color(0xFF283444),
                RoundedCornerShape(8.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(
                checkedColor = Color(0xFFFF5252),
                uncheckedColor = Color(0xFF8CA0B5),
                checkmarkColor = Color.White
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Manutenção corretiva",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (checked) Color(0xFFFF8A80) else Color(0xFFF2F6FA)
                )
            )
            Text(
                text = "Marque quando for reparo corretivo ou falha não programada",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    color = Color(0xFF9EADBD)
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
    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF4444)
                )
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD6E2EE))
            )
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "EXCLUIR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !isSubmitting,
                isLoading = isSubmitting,
                onClick = onConfirm,
                height = 42.dp
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
private fun DateSelectorRow(
    label: String,
    dateMillis: Long?,
    onDateSelected: (Long) -> Unit,
    onClear: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val displayText = dateMillis?.let { Formatters.formatShortDate(it) } ?: "Não selecionada"

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFC4D2E1))
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xFF161C24))
                    .border(1.dp, Color(0xFF384656), RoundedCornerShape(6.dp))
                    .clickable {
                        val cal = Calendar.getInstance().apply {
                            if (dateMillis != null) timeInMillis = dateMillis
                        }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                val chosen = Calendar.getInstance().apply {
                                    set(y, m, d, 12, 0, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }
                                onDateSelected(chosen.timeInMillis)
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH)
                        ).show()
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarToday,
                    contentDescription = "Selecionar data",
                    tint = Color(0xFFFF9900),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFF2F6FA)
                    )
                )
            }

            if (onClear != null && dateMillis != null) {
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(onClick = onClear) {
                    Text("Limpar", fontSize = 11.sp, color = Color(0xFF9EADBD))
                }
            }
        }
    }
}

@Composable
private fun maintenanceFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFFFF9900),
    unfocusedBorderColor = Color(0xFF384656),
    disabledBorderColor = Color(0xFF28323F),
    focusedContainerColor = Color(0xFF161C24),
    unfocusedContainerColor = Color(0xFF11161E),
    disabledContainerColor = Color(0xFF0E131A),
    focusedTextColor = Color(0xFFF2F6FA),
    unfocusedTextColor = Color(0xFFD6E2EE),
    disabledTextColor = Color(0xFF9EADBD),
    focusedLabelColor = Color(0xFFFF9900),
    unfocusedLabelColor = Color(0xFF9EADBD)
)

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
    val allPlans = uiState.planSnapshots.map { it.plan }
    val configuredSources = allPlans.filter { MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE }
    val sourcePlan = uiState.copySourcePlan
    val destinationPlans = allPlans.filter { it.id != sourcePlan?.id }
    val tracksKm = uiState.copyCriterion == MaintenanceCriterion.KM || uiState.copyCriterion == MaintenanceCriterion.BOTH
    val tracksDate = uiState.copyCriterion == MaintenanceCriterion.DATE || uiState.copyCriterion == MaintenanceCriterion.BOTH

    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        containerColor = Color(0xFF131922),
        shape = CutCornerShape(12.dp),
        title = {
            Text(
                text = "COPIAR CONFIGURAÇÃO PREVENTIVA",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF)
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
                    text = "Copia apenas critério, intervalos e avisos antecipados. Históricos e datas da última troca nunca são copiados.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        color = Color(0xFF9EADBD)
                    )
                )

                Text(
                    text = "1. ITEM DE ORIGEM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFFF9900)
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
                                .testTag("copy_source_chip_${src.itemKey}")
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color(0xFF1B2330))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFF00E5FF) else Color(0xFF384656),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectSourcePlan(src) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = src.name,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color(0xFF00E5FF) else Color(0xFFD6E2EE)
                                )
                            )
                        }
                    }
                }

                Text(
                    text = "2. CRITÉRIO E INTERVALOS A COPIAR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFFF9900)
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
                                .testTag("copy_criterion_chip_${criterion.id.lowercase()}")
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) Color(0xFFFF6600) else Color(0xFF1B2330))
                                .border(
                                    1.dp,
                                    if (selected) Color(0xFFFFB300) else Color(0xFF384656),
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onCriterionChanged(criterion) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = criterion.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) Color.White else Color(0xFF9EADBD)
                                )
                            )
                        }
                    }
                }

                if (tracksKm) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.copyIntervalKmStr,
                            onValueChange = onIntervalKmChanged,
                            label = { Text("Intervalo (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_copy_interval_km")
                        )
                        OutlinedTextField(
                            value = uiState.copyWarningKmStr,
                            onValueChange = onWarningKmChanged,
                            label = { Text("Aviso antes (km)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (tracksDate) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.copyIntervalDaysStr,
                            onValueChange = onIntervalDaysChanged,
                            label = { Text("Intervalo (dias)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_copy_interval_days")
                        )
                        OutlinedTextField(
                            value = uiState.copyWarningDaysStr,
                            onValueChange = onWarningDaysChanged,
                            label = { Text("Aviso antes (dias)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = maintenanceFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text(
                    text = "3. ITENS DE DESTINO (${uiState.copySelectedTargetIds.size} selecionado(s))",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFFF9900)
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    destinationPlans.forEach { target ->
                        val isChecked = uiState.copySelectedTargetIds.contains(target.id)
                        val alreadyConfigured = MaintenanceCriterion.fromId(target.criterion) != MaintenanceCriterion.NONE
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("copy_target_row_${target.itemKey}")
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isChecked) Color(0xFF1A2A38) else Color(0xFF10151E))
                                .border(
                                    1.dp,
                                    if (isChecked) Color(0xFF00E5FF) else Color(0xFF283444),
                                    RoundedCornerShape(8.dp)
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
                                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Normal,
                                        color = Color(0xFFF2F6FA)
                                    )
                                )
                                Text(
                                    text = if (alreadyConfigured) {
                                        "Já configurado (${MaintenanceCriterion.fromId(target.criterion).label})"
                                    } else {
                                        "Sem configuração"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        color = if (alreadyConfigured) Color(0xFFFFB800) else Color(0xFF8CA0B5)
                                    )
                                )
                            }
                            Text(
                                text = if (isChecked) "SELECIONADO" else "MARCAR",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isChecked) Color(0xFF00E5FF) else Color(0xFF8CA0B5)
                                )
                            )
                        }
                    }
                }

                if (uiState.copyConfigError != null) {
                    Text(
                        text = uiState.copyConfigError,
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        },
        confirmButton = {
            AutovexIndustrialButton(
                text = "COPIAR REGRA",
                icon = Icons.Filled.CheckCircle,
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = !uiState.isSubmitting && uiState.copySelectedTargetIds.isNotEmpty(),
                isLoading = uiState.isSubmitting,
                onClick = onRequestApply,
                height = 44.dp,
                testTag = "btn_apply_copy_config"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uiState.isSubmitting) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )

    if (uiState.showCopyOverwriteConfirm) {
        val overwrittenNames = uiState.planSnapshots
            .map { it.plan }
            .filter {
                uiState.copySelectedTargetIds.contains(it.id) &&
                    MaintenanceCriterion.fromId(it.criterion) != MaintenanceCriterion.NONE
            }
            .joinToString(", ") { it.name }

        AlertDialog(
            onDismissRequest = { if (!uiState.isSubmitting) onDismissOverwrite() },
            containerColor = Color(0xFF131922),
            shape = CutCornerShape(12.dp),
            title = {
                Text(
                    text = "SOBRESCREVER CONFIGURAÇÕES?",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFB800)
                    )
                )
            },
            text = {
                Text(
                    text = "Os seguintes itens já possuem regras configuradas e serão atualizados: $overwrittenNames.\n\nO histórico de serviços realizados e a última manutenção de cada item serão preservados.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFD6E2EE))
                )
            },
            confirmButton = {
                AutovexIndustrialButton(
                    text = "SOBRESCREVER",
                    type = IndustrialButtonType.ORANGE_PRIMARY,
                    enabled = !uiState.isSubmitting,
                    isLoading = uiState.isSubmitting,
                    onClick = onConfirmOverwrite,
                    height = 42.dp,
                    testTag = "btn_confirm_copy_overwrite"
                )
            },
            dismissButton = {
                TextButton(onClick = onDismissOverwrite, enabled = !uiState.isSubmitting) {
                    Text("VOLTAR", color = Color(0xFF9EADBD))
                }
            }
        )
    }
}

