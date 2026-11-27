package com.example.features.tolls

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.core.ocr.TollTicketOcrProcessor
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollDuplicateConflict
import com.example.domain.model.TollManualField
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollPaymentMethod
import androidx.compose.foundation.layout.Box
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.components.blendDarkCrystalTint
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TollManualEntryDialog(
    state: ManualTollEntryUiState,
    onDismiss: () -> Unit,
    onDateChanged: (String) -> Unit,
    onTimeChanged: (String) -> Unit,
    onHighwayChanged: (String) -> Unit,
    onPlazaChanged: (String) -> Unit,
    onConcessionaireChanged: (String) -> Unit,
    onAmountChanged: (String) -> Unit,
    onPaymentMethodChanged: (TollPaymentMethod) -> Unit,
    onTripSelected: (Long?) -> Unit,
    onReimbursableChanged: (Boolean) -> Unit,
    onProcessTicketOcr: (Uri, File?) -> Unit,
    onNotifyError: (String) -> Unit,
    onSubmit: () -> Unit,
    onShowOcrDetails: () -> Unit,
    onDismissOcrDetails: () -> Unit
) {
    val context = LocalContext.current
    var pendingCameraTarget by remember { mutableStateOf<Pair<File, Uri>?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            pendingCameraTarget?.first?.let(TollTicketOcrProcessor::cleanupTempFile)
            pendingCameraTarget = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val target = pendingCameraTarget
        pendingCameraTarget = null
        if (captured && target != null) {
            onProcessTicketOcr(target.second, target.first)
        } else {
            TollTicketOcrProcessor.cleanupTempFile(target?.first)
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onProcessTicketOcr(uri, null)
        }
    }

    val fuelTheme = LocalFuelVisualTheme.current
    val isOcrRunning = state.ocrStatus == TollOcrStatus.PREPARING_IMAGE ||
        state.ocrStatus == TollOcrStatus.READING_TEXT

    val baseFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = fuelTheme.primary,
        unfocusedBorderColor = Color(0xFF3A4858),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = fuelTheme.primary,
        unfocusedLabelColor = TextMuted
    )

    val reviewFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = StatusAmber,
        unfocusedBorderColor = StatusAmber,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = StatusAmber,
        unfocusedLabelColor = StatusAmber
    )

    if (state.showOcrDetailsDialog && state.lastOcrResult != null) {
        TollOcrDetailsDialog(
            result = state.lastOcrResult!!,
            onDismiss = onDismissOcrDetails,
            onRetry = {
                onDismissOcrDetails()
            }
        )
    }

    AlertDialog(
        onDismissRequest = {
            if (!state.isSaving && !isOcrRunning) {
                pendingCameraTarget?.first?.let(TollTicketOcrProcessor::cleanupTempFile)
                pendingCameraTarget = null
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth(0.92f)
            .widthIn(max = 420.dp)
            .testTag("dialog_manual_toll_entry"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextPrimary)
                Text(
                    text = "LANÇAR PEDÁGIO MANUAL",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = fuelTheme.primary,
                    hasAccentSeam = true,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "LEITURA AUTOMÁTICA DO TICKET (OCR OFFLINE)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        )
                        Text(
                            text = "A foto é processada apenas durante a leitura e descartada em seguida. Nada é armazenado.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutovexIndustrialButton(
                                text = "TIRAR FOTO",
                                icon = Icons.Filled.CameraAlt,
                                type = IndustrialButtonType.STEEL_SECONDARY,
                                enabled = !isOcrRunning && !state.isSaving,
                                onClick = {
                                    runCatching {
                                        TollTicketOcrProcessor.createTempCameraCaptureTarget(context)
                                    }.onSuccess { target ->
                                        pendingCameraTarget = target
                                        cameraLauncher.launch(target.second)
                                    }.onFailure { err ->
                                        onNotifyError(err.message ?: "Não foi possível preparar captura de câmera.")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "btn_ocr_camera"
                            )
                            AutovexIndustrialButton(
                                text = "GALERIA",
                                icon = Icons.Filled.PhotoLibrary,
                                type = IndustrialButtonType.STEEL_SECONDARY,
                                enabled = !isOcrRunning && !state.isSaving,
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                testTag = "btn_ocr_gallery"
                            )
                        }

                        if (state.ocrStatus != TollOcrStatus.IDLE) {
                            TollOcrStatusBanner(status = state.ocrStatus)
                        }

                        if (state.lastOcrResult != null) {
                            AutovexIndustrialButton(
                                text = "VER DETALHES DO RECONHECIMENTO",
                                icon = Icons.Filled.ReceiptLong,
                                type = IndustrialButtonType.STEEL_SECONDARY,
                                enabled = !isOcrRunning && !state.isSaving,
                                onClick = onShowOcrDetails,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "btn_ocr_details"
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateReview = TollManualField.DATE in state.fieldsNeedingReview
                    AutovexGlassTextField(
                        value = state.dateText,
                        onValueChange = onDateChanged,
                        label = { Text("Data (dd/MM/aaaa) *") },
                        supportingText = if (dateReview) {
                            { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                        } else null,
                        singleLine = true,
                        accentColor = if (dateReview) StatusAmber else fuelTheme.primary,
                        modifier = Modifier
                            .weight(1.2f)
                            .testTag("input_manual_toll_date")
                    )

                    val timeReview = TollManualField.TIME in state.fieldsNeedingReview
                    AutovexGlassTextField(
                        value = state.timeText,
                        onValueChange = onTimeChanged,
                        label = { Text("Horário (HH:mm) *") },
                        supportingText = if (timeReview) {
                            { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                        } else null,
                        singleLine = true,
                        accentColor = if (timeReview) StatusAmber else fuelTheme.primary,
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("input_manual_toll_time")
                    )
                }

                val concReview = TollManualField.CONCESSIONAIRE in state.fieldsNeedingReview
                AutovexGlassTextField(
                    value = state.concessionaire,
                    onValueChange = onConcessionaireChanged,
                    label = { Text("Concessionária *") },
                    supportingText = if (concReview) {
                        { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                    } else null,
                    singleLine = true,
                    accentColor = if (concReview) StatusAmber else fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_manual_toll_concessionaire")
                )

                val hwReview = TollManualField.HIGHWAY in state.fieldsNeedingReview
                AutovexGlassTextField(
                    value = state.highway,
                    onValueChange = onHighwayChanged,
                    label = { Text("Rodovia") },
                    supportingText = if (hwReview) {
                        { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                    } else null,
                    singleLine = true,
                    accentColor = if (hwReview) StatusAmber else fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_manual_toll_highway")
                )

                val plazaReview = TollManualField.PLAZA in state.fieldsNeedingReview
                AutovexGlassTextField(
                    value = state.plaza,
                    onValueChange = onPlazaChanged,
                    label = { Text("Praça de pedágio") },
                    supportingText = if (plazaReview) {
                        { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                    } else null,
                    singleLine = true,
                    accentColor = if (plazaReview) StatusAmber else fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_manual_toll_plaza")
                )

                val amountReview = TollManualField.AMOUNT in state.fieldsNeedingReview
                AutovexGlassTextField(
                    value = state.amountRaw,
                    onValueChange = onAmountChanged,
                    label = { Text("Valor pago (R$) *") },
                    supportingText = if (amountReview) {
                        { Text("Revisar dado extraído", color = TextSecondary, fontSize = 10.sp) }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    accentColor = if (amountReview) StatusAmber else fuelTheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_manual_toll_amount")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Forma de pagamento *",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TollPaymentMethod.entries.forEach { method ->
                            val selected = state.paymentMethod == method
                            Box(
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 44.dp)
                                    .testTag("chip_payment_${method.name}")
                                    .opticalLiquidGlassChip(
                                        isSelected = selected,
                                        accentColor = fuelTheme.primary,
                                        cornerRadius = 11.dp
                                    )
                                    .clickable { onPaymentMethodChanged(method) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = method.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (selected) Color.White else TextSecondary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0x45FFFFFF))

                TollWorkTripAssociationSelector(
                    matchingTrips = state.matchingWorkTrips,
                    selectedTripId = state.selectedTripId,
                    onTripSelected = onTripSelected
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onReimbursableChanged(!state.isReimbursable) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = state.isReimbursable,
                        onCheckedChange = onReimbursableChanged,
                        colors = CheckboxDefaults.colors(checkedColor = fuelTheme.primary),
                        modifier = Modifier.testTag("chk_manual_toll_reimbursable")
                    )
                    Text(
                        text = "Reembolsável pela empresa",
                        style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                    )
                }

                state.formError?.let { err ->
                    Surface(
                        color = StatusRed.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = if (state.isSaving) "SALVANDO..." else "CONFIRMAR LANÇAMENTO",
                onClick = onSubmit,
                enabled = !state.isSaving && !isOcrRunning,
                accentColor = fuelTheme.primary,
                isPrimary = true,
                testTag = "btn_save_manual_toll"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "CANCELAR",
                onClick = {
                    pendingCameraTarget?.first?.let(TollTicketOcrProcessor::cleanupTempFile)
                    pendingCameraTarget = null
                    onDismiss()
                },
                enabled = !state.isSaving,
                accentColor = TextMuted
            )
        }
    )
}

@Composable
private fun TollOcrStatusBanner(status: TollOcrStatus) {
    val fuelTheme = LocalFuelVisualTheme.current
    val (accent, isBusy) = when (status) {
        TollOcrStatus.PREPARING_IMAGE -> fuelTheme.highlight to true
        TollOcrStatus.READING_TEXT -> fuelTheme.primary to true
        TollOcrStatus.COMPLETED -> StatusGreen to false
        TollOcrStatus.NEEDS_REVIEW -> StatusAmber to false
        TollOcrStatus.FAILED -> StatusRed to false
        TollOcrStatus.IDLE -> TextMuted to false
    }

    Surface(
        color = accent.copy(alpha = 0.20f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.60f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("banner_ocr_status")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    color = fuelTheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(14.dp)
                )
            } else {
                Icon(
                    imageVector = if (status == TollOcrStatus.COMPLETED) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = TextPrimary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
private fun TollWorkTripAssociationSelector(
    matchingTrips: List<TripEntryEntity>,
    selectedTripId: Long?,
    onTripSelected: (Long?) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "Deslocamento correspondente (Trabalho finalizado)",
            style = MaterialTheme.typography.labelSmall.copy(
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )
        )

        when {
            matchingTrips.isEmpty() -> {
                Text(
                    text = "Nenhum deslocamento profissional finalizado coincide com esta data/horário. Será salvo como Sem vínculo.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                )
            }
            matchingTrips.size > 1 && selectedTripId == null -> {
                Text(
                    text = "Mais de 1 deslocamento coincide com este horário. Selecione o correto ou mantenha Sem vínculo:",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                )
            }
        }

        Surface(
            onClick = { onTripSelected(null) },
            color = if (selectedTripId == null) fuelTheme.primary.copy(alpha = 0.22f) else blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                1.dp,
                if (selectedTripId == null) fuelTheme.primary else Color(0x55FFFFFF)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("trip_option_none")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedTripId == null,
                    onClick = { onTripSelected(null) },
                    colors = RadioButtonDefaults.colors(selectedColor = fuelTheme.primary)
                )
                Text(
                    text = "Sem vínculo (lançamento avulso)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (selectedTripId == null) TextPrimary else TextSecondary
                    )
                )
            }
        }

        matchingTrips.forEach { trip ->
            val selected = selectedTripId == trip.id
            val endTs = trip.endTimestamp ?: trip.startTimestamp
            val periodText = "${Formatters.formatDate(trip.startTimestamp)} → ${Formatters.formatTimeOnly(endTs)}"
            Surface(
                onClick = { onTripSelected(trip.id) },
                color = if (selected) StatusGreen.copy(alpha = 0.22f) else blendDarkCrystalTint(fuelTheme.primary, 0.18f, alpha = 0.65f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (selected) StatusGreen else Color(0x55FFFFFF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("trip_option_${trip.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onTripSelected(trip.id) },
                        colors = RadioButtonDefaults.colors(selectedColor = StatusGreen)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${trip.origin} → ${trip.destination}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$periodText • ${Formatters.formatKm((trip.endOdometer ?: trip.startOdometer) - trip.startOdometer)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextMuted,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TollManualDuplicateDialog(
    conflicts: List<TollDuplicateConflict>,
    onCancel: () -> Unit,
    onConfirmSaveAnyway: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("dialog_manual_toll_duplicate"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = TextPrimary)
                Text(
                    text = "POSSÍVEL DUPLICIDADE",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Encontramos passagem(ns) semelhante(s) já salva(s) no histórico (manual ou extrato Veloe). Deseja confirmar este lançamento mesmo assim?",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                )
                conflicts.take(3).forEach { conflict ->
                    val existing = conflict.existingEntry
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
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = conflict.reason,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${existing.concessionaire} • ${Formatters.formatCurrency(existing.amount)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary)
                            )
                            val placeText = listOfNotNull(
                                existing.highway.takeIf { it.isNotBlank() && it != "Não informada" },
                                existing.plaza.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            Text(
                                text = "${existing.dateText} ${existing.timeText}" + if (placeText.isNotEmpty()) " • $placeText" else "",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "SALVAR MESMO ASSIM",
                onClick = onConfirmSaveAnyway,
                accentColor = fuelTheme.primary,
                isPrimary = true,
                testTag = "btn_confirm_manual_duplicate"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "REVISAR / CANCELAR",
                onClick = onCancel,
                accentColor = TextMuted,
                testTag = "btn_cancel_manual_duplicate"
            )
        }
    )
}

@Composable
internal fun TollOcrDetailsDialog(
    result: com.example.domain.model.TollTicketOcrResult,
    onDismiss: () -> Unit,
    onRetry: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = blendDarkCrystalTint(fuelTheme.primary, 0.14f, alpha = 0.96f),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier.testTag("dialog_ocr_details"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.ReceiptLong, contentDescription = null, tint = TextPrimary)
                Text(
                    text = "DETALHES DO RECONHECIMENTO OCR",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                        Text(
                            text = "1. RESULTADO DO PROCESSAMENTO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        )
                        Text("Status: ${result.status.label}", style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary))
                        Text("Imagem acessada: ${if (result.imageAccessed) "Sim" else "Não"}", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        Text("Decodificação: ${if (result.decodeCompleted) "Concluída" else "Falha"}", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        Text("OCR executado: ${if (result.ocrExecuted) "Sim" else "Não"}", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        Text("Linhas reconhecidas: ${result.recognizedLinesCount}", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                        Text("Campos identificados: ${result.identifiedFieldsCount}/6", style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary))
                    }
                }

                result.failureReason?.let { reason ->
                    Surface(
                        color = StatusRed.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.60f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "MOTIVO DA FALHA / DIAGNÓSTICO (${reason.name})",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 10.sp
                                )
                            )
                            Text(
                                text = result.diagnosticMessage.ifBlank { reason.diagnosticMessage },
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                            )
                        }
                    }
                }

                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    accentColor = StatusGreen,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "2. CAMPOS IDENTIFICADOS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        )
                        val identifiedItems = listOf(
                            "Data" to result.dateText,
                            "Horário" to result.timeText,
                            "Rodovia" to result.highway,
                            "Praça" to result.plaza,
                            "Concessionária" to result.concessionaire,
                            "Valor" to result.amountText
                        )
                        identifiedItems.forEach { (label, value) ->
                            val isFound = value.isNotBlank()
                            Text(
                                text = "• $label: ${if (isFound) value else "(Não identificado)"}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (isFound) TextPrimary else TextMuted
                                )
                            )
                        }
                    }
                }

                if (result.fieldsNeedingReview.isNotEmpty()) {
                    Surface(
                        color = StatusAmber.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.60f))
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "3. CAMPOS PENDENTES DE REVISÃO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 10.sp
                                )
                            )
                            result.fieldsNeedingReview.forEach { field ->
                                Text(
                                    text = "• ${field.label}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            AutovexGlassActionButton(
                text = "PREENCHER / REVISAR MANUALMENTE",
                onClick = onDismiss,
                accentColor = fuelTheme.primary,
                isPrimary = true,
                testTag = "btn_close_ocr_details"
            )
        },
        dismissButton = {
            AutovexGlassActionButton(
                text = "TENTAR OUTRA FOTO",
                onClick = onRetry,
                accentColor = TextSecondary,
                testTag = "btn_retry_ocr"
            )
        }
    )
}
