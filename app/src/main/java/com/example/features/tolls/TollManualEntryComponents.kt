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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Warning
import com.example.ui.components.AutovexDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.ocr.TollTicketOcrProcessor
import com.example.core.util.Formatters
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollDuplicateConflict
import com.example.domain.model.TollManualField
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollPaymentMethod
import androidx.compose.foundation.layout.Box
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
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

    if (state.showOcrDetailsDialog && state.lastOcrResult != null) {
        TollOcrDetailsDialog(
            result = state.lastOcrResult!!,
            onDismiss = onDismissOcrDetails,
            onRetry = {
                onDismissOcrDetails()
            }
        )
    }

    AutovexDialog(
        onDismissRequest = {
            if (!state.isSaving && !isOcrRunning) {
                pendingCameraTarget?.first?.let(TollTicketOcrProcessor::cleanupTempFile)
                pendingCameraTarget = null
                onDismiss()
            }
        },
        title = "LANÇAR PEDÁGIO MANUAL",
        icon = Icons.Filled.ReceiptLong,
        confirmText = if (state.isSaving) "SALVANDO..." else "CONFIRMAR LANÇAMENTO",
        onConfirm = onSubmit,
        confirmEnabled = !state.isSaving && !isOcrRunning,
        confirmLoading = state.isSaving,
        dismissText = "CANCELAR",
        onDismiss = {
            if (!state.isSaving) {
                pendingCameraTarget?.first?.let(TollTicketOcrProcessor::cleanupTempFile)
                pendingCameraTarget = null
                onDismiss()
            }
        },
        dismissEnabled = !state.isSaving,
        dismissOnBackPress = !state.isSaving && !isOcrRunning,
        dismissOnClickOutside = !state.isSaving && !isOcrRunning,
        accentColor = fuelTheme.primary,
        testTag = "dialog_manual_toll_entry",
        confirmButtonTestTag = "btn_save_manual_toll",
        dismissButtonTestTag = "btn_cancel_manual_toll"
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
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                Text(
                    text = "A foto é processada apenas durante a leitura e descartada em seguida. Nada é armazenado.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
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
                    fontFamily = InterFontFamily,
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
                            .defaultMinSize(minHeight = 48.dp)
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
                                fontFamily = InterFontFamily,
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
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary
                )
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
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .padding(8.dp)
                        .testTag("manual_toll_error_text")
                )
            }
        }
    }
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
            text = "Sugestões de viagem para associar (Pessoal ou Trabalho)",
            style = MaterialTheme.typography.labelSmall.copy(
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )
        )

        Text(
            text = "Sugestões ordenadas por proximidade de horário e compatibilidade de local/rota. Nenhuma viagem será vinculada sem sua confirmação.",
            style = MaterialTheme.typography.labelSmall.copy(
                color = TextMuted,
                fontSize = 10.sp
            )
        )

        when {
            matchingTrips.isEmpty() -> {
                Text(
                    text = "Nenhuma viagem próxima encontrada pela data, horário e local informado. Você poderá salvar sem vínculo.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                )
            }
            matchingTrips.size == 1 && selectedTripId == null -> {
                Text(
                    text = "Encontramos uma viagem compatível. Confira os dados e toque nela para confirmar a associação, ou mantenha Sem vínculo:",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                )
            }
            matchingTrips.size > 1 && selectedTripId == null -> {
                Text(
                    text = "Estas viagens são as mais compatíveis com a passagem. Confira o destino e o horário e toque na correta, ou mantenha Sem vínculo:",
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
    AutovexDialog(
        onDismissRequest = onCancel,
        title = "POSSÍVEL DUPLICIDADE",
        icon = Icons.Filled.Warning,
        confirmText = "SALVAR MESMO ASSIM",
        onConfirm = onConfirmSaveAnyway,
        dismissText = "REVISAR / CANCELAR",
        onDismiss = onCancel,
        accentColor = StatusAmber,
        confirmAccentColor = fuelTheme.primary,
        testTag = "dialog_manual_toll_duplicate",
        confirmButtonTestTag = "btn_confirm_manual_duplicate",
        dismissButtonTestTag = "btn_cancel_manual_duplicate"
    ) {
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
}

@Composable
internal fun TollOcrDetailsDialog(
    result: com.example.domain.model.TollTicketOcrResult,
    onDismiss: () -> Unit,
    onRetry: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "DETALHES DO RECONHECIMENTO OCR",
        icon = Icons.Filled.ReceiptLong,
        confirmText = "PREENCHER / REVISAR MANUALMENTE",
        onConfirm = onDismiss,
        dismissText = "TENTAR OUTRA FOTO",
        onDismiss = onRetry,
        accentColor = fuelTheme.primary,
        testTag = "dialog_ocr_details",
        confirmButtonTestTag = "btn_close_ocr_details",
        dismissButtonTestTag = "btn_retry_ocr"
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
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 10.sp
                    )
                )
                Text("Status: ${result.status.label}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextPrimary))
                Text("Imagem acessada: ${if (result.imageAccessed) "Sim" else "Não"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
                Text("Decodificação: ${if (result.decodeCompleted) "Concluída" else "Falha"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
                Text("OCR executado: ${if (result.ocrExecuted) "Sim" else "Não"}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
                Text("Linhas reconhecidas: ${result.recognizedLinesCount}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
                Text("Campos identificados: ${result.identifiedFieldsCount}/6", style = MaterialTheme.typography.bodySmall.copy(fontFamily = InterFontFamily, color = TextSecondary))
            }
        }

        result.failureReason?.let { reason ->
            Surface(
                color = StatusRed.copy(alpha = 0.20f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, StatusRed.copy(alpha = 0.60f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "MOTIVO DA FALHA / DIAGNÓSTICO (${reason.name})",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.sp
                        )
                    )
                    Text(
                        text = result.diagnosticMessage.ifBlank { reason.diagnosticMessage },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary
                        )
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
                        fontFamily = RajdhaniFontFamily,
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
                            fontFamily = InterFontFamily,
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
                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.60f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "3. CAMPOS PENDENTES DE REVISÃO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 10.sp
                        )
                    )
                    result.fieldsNeedingReview.forEach { field ->
                        Text(
                            text = "• ${field.label}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextPrimary
                            )
                        )
                    }
                }
            }
        }
    }
}
