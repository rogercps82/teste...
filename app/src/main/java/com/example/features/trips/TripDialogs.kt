package com.example.features.trips

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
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
import java.util.Locale

@Composable
internal fun tripFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Color(0xFFFF7A00),
    unfocusedBorderColor = Color(0xFF384656),
    focusedLabelColor = Color(0xFFFF7A00),
    unfocusedLabelColor = Color(0xFF9EAEC2),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White
)

@Composable
fun FinishTripDialog(
    activeTrip: TripEntryEntity,
    currentVehicleOdometer: Double = activeTrip.startOdometer,
    externalError: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (endOdometer: Double, closeDay: Boolean) -> Unit
) {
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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "FINALIZAR DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!shownError.isNullOrBlank()) {
                    Text(text = shownError, color = Color(0xFFFF5252), fontSize = 11.5.sp)
                }
                Text(
                    text = "${activeTrip.origin} ➔ ${activeTrip.destination}\nInício: ${Formatters.formatNumber(activeTrip.startOdometer, 0)} km • ${Formatters.formatDate(activeTrip.startTimestamp)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4))
                )

                OutlinedTextField(
                    value = endOdometerText,
                    onValueChange = {
                        endOdometerText = it
                        localError = null
                    },
                    label = { Text("Odômetro Final (km) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_finish_end_odometer")
                )

                if (activeTrip.isResidence) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF00E5FF).copy(alpha = 0.1f),
                        border = BorderStroke(1.dp, Color(0xFF00E5FF).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Este foi o último deslocamento do dia?",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
                                    color = if (closeDay) Color(0xFF00E5FF) else Color(0xFF1D2430),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { closeDay = true }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Sim, encerrar dia",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (closeDay) Color.Black else Color(0xFF9EAEC2)
                                        ),
                                        modifier = Modifier.padding(6.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Surface(
                                    shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
                                    color = if (!closeDay) Color(0xFFFF7A00) else Color(0xFF1D2430),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { closeDay = false }
                                        .padding(vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Não, continuarei",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = if (!closeDay) Color.Black else Color(0xFF9EAEC2)
                                        ),
                                        modifier = Modifier.padding(6.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val odo = endOdometerText.replace(",", ".").toDoubleOrNull()
                    if (odo == null || !odo.isFinite() || odo < activeTrip.startOdometer) {
                        localError = "O odômetro final deve ser maior ou igual ao inicial (${Formatters.formatNumber(activeTrip.startOdometer, 0)} km)."
                        return@TextButton
                    }
                    onConfirm(odo, closeDay)
                },
                modifier = Modifier.testTag("btn_confirm_finish_trip")
            ) {
                Text("FINALIZAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("btn_cancel_finish_trip")) {
                Text("CANCELAR", color = Color(0xFF9EADBD))
            }
        }
    )
}

@Composable
fun EditTripDialog(
    trip: TripEntryEntity,
    homeAddress: String,
    onDismiss: () -> Unit,
    onSave: (TripEntryEntity) -> Unit
) {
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
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "EDITAR DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF00E5FF)
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMessage != null) {
                    Text(text = errorMessage!!, color = Color(0xFFFF5252), fontSize = 11.5.sp)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("TRABALHO" to Color(0xFFFF7A00), "PESSOAL" to Color(0xFF00E5FF)).forEach { (key, color) ->
                        Surface(
                            shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp),
                            color = if (purpose == key) color else Color(0xFF1D2430),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { purpose = key }
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (purpose == key) Color.Black else Color(0xFF9EAEC2)
                                ),
                                modifier = Modifier.padding(8.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("Origem *") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Destino *") },
                    singleLine = true,
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (homeAddress.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                destination = homeAddress
                                isResidence = true
                            }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, tint = Color(0xFF00E5FF), modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Usar Residência: $homeAddress",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF00E5FF))
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isResidence, onCheckedChange = { isResidence = it })
                    Text("Destino é Residência", style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA)))
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startOdoText,
                        onValueChange = { startOdoText = it },
                        label = { Text("KM Inicial") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = tripFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    if (trip.endTimestamp != null) {
                        OutlinedTextField(
                            value = endOdoText,
                            onValueChange = { endOdoText = it },
                            label = { Text("KM Final") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            colors = tripFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (purpose == "TRABALHO") {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text("Tarifa / KM (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = tripFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações") },
                    colors = tripFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val destTrim = destination.trim()
                    val orgTrim = origin.trim()
                    val sOdo = startOdoText.replace(",", ".").toDoubleOrNull()
                    val eOdo = if (trip.endTimestamp != null) endOdoText.replace(",", ".").toDoubleOrNull() else null
                    val rate = rateText.replace(",", ".").toDoubleOrNull() ?: trip.ratePerKm

                    if (orgTrim.isBlank() || destTrim.isBlank()) {
                        errorMessage = "Origem e destino são obrigatórios."
                        return@TextButton
                    }
                    if (sOdo == null || sOdo < 0.0) {
                        errorMessage = "Odômetro inicial inválido."
                        return@TextButton
                    }
                    if (trip.endTimestamp != null && (eOdo == null || eOdo < sOdo)) {
                        errorMessage = "Odômetro final deve ser >= ao inicial."
                        return@TextButton
                    }
                    if (rate < 0.0) {
                        errorMessage = "Tarifa por km inválida."
                        return@TextButton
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
                            notes = notes.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("btn_save_edited_trip")
            ) {
                Text("SALVAR", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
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
fun TripDetailDialog(
    trip: TripEntryEntity,
    associatedTolls: List<TollEntryEntity> = emptyList(),
    receivedAmount: Double = 0.0,
    onEditClick: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val isWork = trip.purpose == "TRABALHO"
    val distance = if (trip.endOdometer != null) (trip.endOdometer - trip.startOdometer).coerceAtLeast(0.0) else 0.0
    val kmReimb = if (isWork && trip.endOdometer != null) distance * trip.ratePerKm else 0.0
    val tollReimb = if (isWork) associatedTolls.filter { it.isReimbursable }.sumOf { it.amount } else 0.0
    val totalExpected = kmReimb + tollReimb
    val pending = (totalExpected - receivedAmount).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141922),
        title = {
            Text(
                text = "DETALHES DO DESLOCAMENTO",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF9900)
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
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

                if (associatedTolls.isNotEmpty()) {
                    TripDetailLine("Pedágios (${associatedTolls.size}):", Formatters.formatCurrency(associatedTolls.sumOf { it.amount }))
                    associatedTolls.forEach { toll ->
                        Text(
                            text = "• ${toll.dateText} ${toll.timeText} • ${toll.concessionaire} (${Formatters.formatCurrency(toll.amount)})",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 10.sp)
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
        },
        confirmButton = {
            Row {
                if (onEditClick != null) {
                    TextButton(onClick = onEditClick) {
                        Text("EDITAR", color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("FECHAR", color = Color(0xFFFF8800), fontWeight = FontWeight.Bold)
                }
            }
        }
    )
}

@Composable
internal fun TripDetailLine(label: String, value: String, singleLineValue: Boolean = true) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF9EB0C4)),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.46f)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold),
            textAlign = TextAlign.End,
            maxLines = if (singleLineValue) 1 else Int.MAX_VALUE,
            softWrap = !singleLineValue,
            overflow = if (singleLineValue) TextOverflow.Ellipsis else TextOverflow.Clip,
            modifier = Modifier.weight(0.54f)
        )
    }
}
