package com.example.features.trips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import com.example.ui.components.AutovexDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TripAnalyticsEngine
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassTextField
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
internal fun tripFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = LocalFuelVisualTheme.current.primary,
    unfocusedBorderColor = Color(0x66FFFFFF),
    focusedLabelColor = TextPrimary,
    unfocusedLabelColor = TextSecondary,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)

@Composable
fun FinishTripDialog(
    activeTrip: TripEntryEntity,
    currentVehicleOdometer: Double = activeTrip.startOdometer,
    externalError: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (endOdometer: Double, closeDay: Boolean) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val suggestedEnd = if (currentVehicleOdometer > activeTrip.startOdometer) {
        currentVehicleOdometer
    } else {
        activeTrip.startOdometer
    }
    var endOdometerText by remember(activeTrip.id) {
        mutableStateOf(String.format(Locale.US, "%.0f", suggestedEnd))
    }
    var closeDay by remember(activeTrip.id) { mutableStateOf(activeTrip.isResidence) }
    var localError by remember { mutableStateOf<String?>(null) }
    val shownError = localError ?: externalError

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "FINALIZAR DESLOCAMENTO",
        icon = Icons.Filled.DirectionsCar,
        confirmText = "FINALIZAR",
        onConfirm = {
            val odo = endOdometerText.replace(",", ".").toDoubleOrNull()
            if (odo == null || !odo.isFinite() || odo < activeTrip.startOdometer) {
                localError = "O odômetro final deve ser maior ou igual ao inicial (${Formatters.formatNumber(activeTrip.startOdometer, 0)} km)."
                return@AutovexDialog
            }
            onConfirm(odo, closeDay)
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_finish_trip",
        confirmButtonTestTag = "btn_confirm_finish_trip",
        dismissButtonTestTag = "btn_cancel_finish_trip"
    ) {
        if (!shownError.isNullOrBlank()) {
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                cornerRadius = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = shownError,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        fontSize = 11.5.sp
                    ),
                    modifier = Modifier.testTag("finish_trip_error_text")
                )
            }
        }
        Text(
            text = "${activeTrip.origin} ➔ ${activeTrip.destination}\nInício: ${Formatters.formatNumber(activeTrip.startOdometer, 0)} km • ${Formatters.formatDate(activeTrip.startTimestamp)}",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary
            )
        )

        AutovexGlassTextField(
            value = endOdometerText,
            onValueChange = {
                endOdometerText = it
                localError = null
            },
            label = { Text("Odômetro Final (km) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_finish_end_odometer")
        )

        if (activeTrip.isResidence) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = fuelTheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, fuelTheme.highlight.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Este foi o último deslocamento do dia?",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("chip_finish_close_day_yes")
                                .opticalLiquidGlassChip(
                                    isSelected = closeDay,
                                    accentColor = fuelTheme.primary,
                                    cornerRadius = 12.dp
                                )
                                .clickable { closeDay = true }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sim, encerrar dia",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (closeDay) TextPrimary else TextSecondary
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("chip_finish_close_day_no")
                                .opticalLiquidGlassChip(
                                    isSelected = !closeDay,
                                    accentColor = fuelTheme.primary,
                                    cornerRadius = 12.dp
                                )
                                .clickable { closeDay = false }
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Não, continuarei",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (!closeDay) TextPrimary else TextSecondary
                                ),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EditTripDialog(
    trip: TripEntryEntity,
    homeAddress: String,
    onDismiss: () -> Unit,
    onSave: (TripEntryEntity) -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    var origin by remember(trip.id) { mutableStateOf(trip.origin) }
    var destination by remember(trip.id) { mutableStateOf(trip.destination) }
    var startOdoText by remember(trip.id) { mutableStateOf(String.format(Locale.US, "%.0f", trip.startOdometer)) }
    var endOdoText by remember(trip.id) {
        mutableStateOf(trip.endOdometer?.let { String.format(Locale.US, "%.0f", it) } ?: "")
    }
    var purpose by remember(trip.id) { mutableStateOf(trip.purpose) }
    var rateText by remember(trip.id) { mutableStateOf(String.format(Locale.US, "%.2f", trip.ratePerKm)) }
    var isResidence by remember(trip.id) { mutableStateOf(trip.isResidence) }
    var notes by remember(trip.id) { mutableStateOf(trip.notes) }
    var editDateTime by remember(trip.id) { mutableStateOf(false) }
    var startTs by remember(trip.id) { mutableStateOf(trip.startTimestamp) }
    var endTs by remember(trip.id) { mutableStateOf(trip.endTimestamp) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "EDITAR DESLOCAMENTO",
        icon = Icons.Filled.Edit,
        confirmText = "SALVAR",
        onConfirm = {
            val destTrim = destination.trim()
            val orgTrim = origin.trim()
            val sOdo = startOdoText.replace(",", ".").toDoubleOrNull()
            val eOdo = if (trip.endTimestamp != null) endOdoText.replace(",", ".").toDoubleOrNull() else null
            val rate = rateText.replace(",", ".").toDoubleOrNull() ?: trip.ratePerKm

            if (orgTrim.isBlank() || destTrim.isBlank()) {
                errorMessage = "Origem e destino são obrigatórios."
                return@AutovexDialog
            }
            if (sOdo == null || sOdo < 0.0) {
                errorMessage = "Odômetro inicial inválido."
                return@AutovexDialog
            }
            if (trip.endTimestamp != null && (eOdo == null || eOdo < sOdo)) {
                errorMessage = "Odômetro final deve ser >= ao inicial."
                return@AutovexDialog
            }
            if (rate < 0.0) {
                errorMessage = "Tarifa por km inválida."
                return@AutovexDialog
            }
            onSave(
                trip.copy(
                    origin = orgTrim,
                    destination = destTrim,
                    startOdometer = sOdo,
                    endOdometer = eOdo,
                    purpose = purpose,
                    ratePerKm = rate,
                    isResidence = isResidence,
                    notes = notes.trim(),
                    startTimestamp = if (editDateTime) startTs else trip.startTimestamp,
                    endTimestamp = if (editDateTime && trip.endTimestamp != null) endTs else trip.endTimestamp
                )
            )
        },
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        accentColor = fuelTheme.primary,
        testTag = "dialog_edit_trip",
        confirmButtonTestTag = "btn_save_edited_trip",
        dismissButtonTestTag = "btn_cancel_edited_trip"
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
                    modifier = Modifier.testTag("edit_trip_error_text")
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("TRABALHO" to fuelTheme.primary, "PESSOAL" to fuelTheme.primary).forEach { (key, color) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("chip_edit_purpose_${key.lowercase()}")
                        .opticalLiquidGlassChip(
                            isSelected = purpose == key,
                            accentColor = color,
                            cornerRadius = 12.dp
                        )
                        .clickable { purpose = key }
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = key,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (purpose == key) TextPrimary else TextSecondary
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        AutovexGlassTextField(
            value = origin,
            onValueChange = {
                origin = it
                errorMessage = null
            },
            label = { Text("Origem *") },
            singleLine = true,
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_edit_trip_origin")
        )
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
                .testTag("input_edit_trip_destination")
        )

        if (homeAddress.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable {
                        destination = homeAddress
                        isResidence = true
                        errorMessage = null
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Home, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Usar Residência: $homeAddress",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextPrimary
                    )
                )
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
                modifier = Modifier.testTag("chk_edit_trip_is_residence")
            )
            Text(
                text = "Destino é Residência",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary
                )
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AutovexGlassTextField(
                value = startOdoText,
                onValueChange = {
                    startOdoText = it
                    errorMessage = null
                },
                label = { Text("KM Inicial") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_edit_trip_start_odo")
            )
            if (trip.endTimestamp != null) {
                AutovexGlassTextField(
                    value = endOdoText,
                    onValueChange = {
                        endOdoText = it
                        errorMessage = null
                    },
                    label = { Text("KM Final") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    accentColor = fuelTheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_edit_trip_end_odo")
                )
            }
        }

        if (purpose == "TRABALHO") {
            AutovexGlassTextField(
                value = rateText,
                onValueChange = {
                    rateText = it
                    errorMessage = null
                },
                label = { Text("Tarifa / KM (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                accentColor = fuelTheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("input_edit_trip_rate")
            )
        }

        AutovexGlassTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text("Observações") },
            accentColor = fuelTheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_edit_trip_notes")
        )

        Spacer(modifier = Modifier.padding(vertical = 2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { editDateTime = !editDateTime },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = editDateTime,
                onCheckedChange = { editDateTime = it },
                modifier = Modifier.testTag("chk_edit_trip_datetime")
            )
            Text(
                text = "Editar data e horário do deslocamento",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary
                )
            )
        }

        if (editDateTime) {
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
                        text = "Início: ${Formatters.formatDate(startTs)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutovexGlassActionButton(
                            text = "Alterar Data Início",
                            onClick = { showStartDatePicker = true },
                            accentColor = fuelTheme.primary,
                            minHeight = 48.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "btn_edit_start_date"
                        )
                        AutovexGlassActionButton(
                            text = "Alterar Hora Início",
                            onClick = { showStartTimePicker = true },
                            accentColor = fuelTheme.primary,
                            minHeight = 48.dp,
                            modifier = Modifier.weight(1f),
                            testTag = "btn_edit_start_time"
                        )
                    }

                    if (endTs != null) {
                        Spacer(modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = "Término: ${Formatters.formatDate(endTs!!)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AutovexGlassActionButton(
                                text = "Alterar Data Término",
                                onClick = { showEndDatePicker = true },
                                accentColor = fuelTheme.primary,
                                minHeight = 48.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_edit_end_date"
                            )
                            AutovexGlassActionButton(
                                text = "Alterar Hora Término",
                                onClick = { showEndTimePicker = true },
                                accentColor = fuelTheme.primary,
                                minHeight = 48.dp,
                                modifier = Modifier.weight(1f),
                                testTag = "btn_edit_end_time"
                            )
                        }
                    }
                }
            }
        }

        if (showStartDatePicker) {
            com.example.ui.components.AutovexDatePickerDialog(
                initialTimestampMs = startTs,
                onDismiss = { showStartDatePicker = false },
                onDateSelected = { ms ->
                    startTs = ms
                    showStartDatePicker = false
                }
            )
        }
        if (showStartTimePicker) {
            com.example.ui.components.AutovexTimePickerDialog(
                initialTimestampMs = startTs,
                onDismiss = { showStartTimePicker = false },
                onTimeSelected = { ms ->
                    startTs = ms
                    showStartTimePicker = false
                }
            )
        }
        if (showEndDatePicker && endTs != null) {
            com.example.ui.components.AutovexDatePickerDialog(
                initialTimestampMs = endTs!!,
                onDismiss = { showEndDatePicker = false },
                onDateSelected = { ms ->
                    endTs = ms
                    showEndDatePicker = false
                }
            )
        }
        if (showEndTimePicker && endTs != null) {
            com.example.ui.components.AutovexTimePickerDialog(
                initialTimestampMs = endTs!!,
                onDismiss = { showEndTimePicker = false },
                onTimeSelected = { ms ->
                    endTs = ms
                    showEndTimePicker = false
                }
            )
        }
    }
}

@Composable
fun TripDetailDialog(
    trip: TripEntryEntity,
    associatedTolls: List<TollEntryEntity> = emptyList(),
    receivedAmount: Double = 0.0,
    onEditClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val isWork = trip.purpose == "TRABALHO"
    val odometerDistance = trip.endOdometer
        ?.let { (it - trip.startOdometer).coerceAtLeast(0.0) }
    val distance = odometerDistance ?: listOfNotNull(
        trip.gpsDistanceKm?.takeIf { it.isFinite() && it > 0.0 },
        trip.odometerRecoveredDistanceKm?.takeIf { it.isFinite() && it > 0.0 }
    ).sum()
    val kmReimb = if (isWork && odometerDistance != null) odometerDistance * trip.ratePerKm else 0.0
    val tollReimb = if (isWork) associatedTolls.filter { it.isReimbursable }.sumOf { it.amount } else 0.0
    val totalExpected = kmReimb + tollReimb
    val pending = (totalExpected - receivedAmount).coerceAtLeast(0.0)

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "DETALHES DO DESLOCAMENTO",
        icon = Icons.Filled.DirectionsCar,
        confirmText = if (onEditClick != null) "EDITAR" else "FECHAR",
        onConfirm = onEditClick ?: onDismiss,
        dismissText = if (onEditClick != null) "FECHAR" else null,
        onDismiss = if (onEditClick != null) onDismiss else null,
        accentColor = fuelTheme.primary,
        testTag = "dialog_trip_detail"
    ) {
        TripDetailLine("Origem:", trip.origin)
        TripDetailLine("Destino:", trip.destination)
        TripDetailLine("Finalidade:", if (isWork) "Trabalho (Profissional)" else "Pessoal")
        TripDetailLine("Início:", Formatters.formatDate(trip.startTimestamp))
        TripDetailLine("Fim:", trip.endTimestamp?.let { Formatters.formatDate(it) } ?: "Em andamento")
        val durationText = when {
            trip.endTimestamp == null -> "Em andamento"
            trip.endTimestamp >= trip.startTimestamp ->
                TripAnalyticsEngine.formatDuration((trip.endTimestamp - trip.startTimestamp) / 60_000L)
            else -> "Não registrado"
        }
        TripDetailLine("Duração:", durationText)
        TripDetailLine("Odômetro Início:", "${Formatters.formatNumber(trip.startOdometer, 0)} km")
        TripDetailLine("Odômetro Fim:", trip.endOdometer?.let { "${Formatters.formatNumber(it, 0)} km" } ?: "Em andamento")
        TripDetailLine("Distância:", "${Formatters.formatNumber(distance, 1)} km")

        if (trip.endTimestamp != null) {
            val tripFuelLiters = trip.estimatedTotalFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
                ?: listOfNotNull(
                    trip.estimatedDrivingFuelLiters?.takeIf { it.isFinite() && it > 0.0 },
                    trip.estimatedIdleFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
                ).takeIf { it.size == 2 }?.sum()?.takeIf { it > 0.0 }
            val averageKmL = if (distance > 0.0 && tripFuelLiters != null) {
                (distance / tripFuelLiters).takeIf { it.isFinite() && it > 0.0 }
            } else null
            TripDetailLine(
                "Consumo médio:",
                averageKmL?.let { "${Formatters.formatNumber(it, 2)} km/L" } ?: "Não disponível"
            )
            TripDetailLine(
                "Combustível estimado:",
                tripFuelLiters?.let { "${Formatters.formatNumber(it, 2)} L" } ?: "Não disponível"
            )
            TripDetailLine(
                "Origem do cálculo:",
                formatFuelEstimateMethod(trip.fuelEstimateMethod),
                singleLineValue = false
            )
        }

        if (associatedTolls.isNotEmpty()) {
            TripDetailLine("Pedágios (${associatedTolls.size}):", Formatters.formatCurrency(associatedTolls.sumOf { it.amount }))
            associatedTolls.forEach { toll ->
                Text(
                    text = "• ${toll.dateText} ${toll.timeText} • ${toll.concessionaire} (${Formatters.formatCurrency(toll.amount)})",
                    style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                )
            }
        } else {
            TripDetailLine("Pedágios:", "Nenhum vinculado")
        }

        if (isWork) {
            TripDetailLine("Tarifa aplicada:", "${Formatters.formatCurrency(trip.ratePerKm)}/km")
            TripDetailLine("Previsto KM:", Formatters.formatCurrency(kmReimb))
            TripDetailLine("Previsto Total:", Formatters.formatCurrency(totalExpected))
            TripDetailLine("Recebido:", Formatters.formatCurrency(receivedAmount))
            TripDetailLine("Pendente:", Formatters.formatCurrency(pending))
        }
        if (trip.notes.isNotBlank()) {
            TripDetailLine("Observações:", trip.notes, singleLineValue = false)
        }
    }
}

@Composable
internal fun TripDetailLine(label: String, value: String, singleLineValue: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.46f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
            textAlign = TextAlign.End,
            maxLines = if (singleLineValue) 1 else Int.MAX_VALUE,
            softWrap = !singleLineValue,
            overflow = if (singleLineValue) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.weight(0.54f)
        )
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
