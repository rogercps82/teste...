package com.example.features.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.database.entity.TripEntryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TripConsumptionRow(
    val trip: TripEntryEntity,
    val distanceKm: Double?,
    val fuelLiters: Double?,
    val averageKmL: Double?,
    val estimated: Boolean
)

@Composable
fun TripConsumptionHistorySection(
    trips: List<TripEntryEntity>,
    modifier: Modifier = Modifier
) {
    val completed = trips.filter { it.endTimestamp != null && it.deletedAt == null }
        .sortedByDescending { it.startTimestamp }
    val rows = completed.map { trip ->
        val odometerDistance = trip.endOdometer?.let { end ->
            (end - trip.startOdometer).takeIf { it.isFinite() && it > 0.0 }
        }
        val recoveredGpsDistance = listOfNotNull(
            trip.gpsDistanceKm?.takeIf { it.isFinite() && it > 0.0 },
            trip.odometerRecoveredDistanceKm?.takeIf { it.isFinite() && it > 0.0 }
        ).sum().takeIf { it > 0.0 }
        val distance = odometerDistance ?: recoveredGpsDistance
        val totalFuel = trip.estimatedTotalFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
            ?: listOfNotNull(
                trip.estimatedDrivingFuelLiters?.takeIf { it.isFinite() && it > 0.0 },
                trip.estimatedIdleFuelLiters?.takeIf { it.isFinite() && it > 0.0 }
            ).takeIf { it.size == 2 }?.sum()?.takeIf { it > 0.0 }
        val average = if (distance != null && totalFuel != null) distance / totalFuel else null
        TripConsumptionRow(
            trip = trip,
            distanceKm = distance,
            fuelLiters = totalFuel,
            averageKmL = average?.takeIf { it.isFinite() && it > 0.0 },
            estimated = true
        )
    }
    val validRows = rows.filter { it.averageKmL != null && it.distanceKm != null && it.fuelLiters != null }
    val totalDistance = validRows.sumOf { it.distanceKm!! }
    val totalFuel = validRows.sumOf { it.fuelLiters!! }
    val weightedAverage = if (totalDistance > 0.0 && totalFuel > 0.0) totalDistance / totalFuel else null
    val dateFormat = rememberTripDateFormat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFF171C22),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF59636E))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "HISTÓRICO DE CONSUMO",
                    color = Color(0xFFFF781F),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    "MÉDIA GERAL PONDERADA",
                    color = Color(0xFFB8C0C8),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        weightedAverage?.let { String.format(Locale("pt", "BR"), "%.2f", it) } ?: "—",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(" km/L", color = Color(0xFFFF781F), fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp))
                }
                Text(
                    if (validRows.isEmpty()) "Ainda não há viagens com distância e combustível estimado suficientes."
                    else "${validRows.size} de ${rows.size} viagens com cálculo disponível • ${String.format(Locale("pt", "BR"), "%.1f", totalDistance)} km • ${String.format(Locale("pt", "BR"), "%.2f", totalFuel)} L",
                    color = Color(0xFFB8C0C8),
                    fontSize = 11.sp
                )
            }
        }

        if (rows.isEmpty()) {
            Text("Nenhum deslocamento finalizado para exibir.", color = Color(0xFFB8C0C8), modifier = Modifier.padding(horizontal = 4.dp))
        } else {
            rows.forEach { row ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFF20262D),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF414B56))
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                dateFormat.format(Date(row.trip.startTimestamp)),
                                color = Color(0xFFB8C0C8),
                                fontSize = 11.sp
                            )
                            Text(
                                row.averageKmL?.let { String.format(Locale("pt", "BR"), "%.2f km/L", it) } ?: "NÃO DISPONÍVEL",
                                color = if (row.averageKmL != null) Color(0xFFFF781F) else Color(0xFFB8C0C8),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "${row.trip.origin}  →  ${row.trip.destination}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                row.distanceKm?.let { "${String.format(Locale("pt", "BR"), "%.1f", it)} km" } ?: "Distância indisponível",
                                color = Color(0xFFB8C0C8),
                                fontSize = 10.sp
                            )
                            Text(
                                row.fuelLiters?.let { "${String.format(Locale("pt", "BR"), "%.2f", it)} L" } ?: "Combustível indisponível",
                                color = Color(0xFFB8C0C8),
                                fontSize = 10.sp
                            )
                        }
                        Text(
                            if (row.averageKmL != null) "Estimativa • ${formatFuelEstimateMethod(row.trip.fuelEstimateMethod)}"
                            else "Sem dados suficientes para calcular esta viagem. A referência histórica não é usada como média da viagem.",
                            color = Color(0xFF929DA8),
                            fontSize = 9.sp
                        )
                    }
                }
            }
        }
    }
}

private fun formatFuelEstimateMethod(method: String?): String = when (method) {
    "ECU_INSTANT_ESTIMATE_PLUS_HISTORICAL_FALLBACK", "OBD_INSTANT_PLUS_HISTORICAL_FALLBACK" -> "ECU (MAP/IAT/RPM) + histórico"
    "ECU_INSTANT_ESTIMATE", "OBD_INSTANT" -> "ECU (MAP/IAT/RPM)"
    "HISTORICAL_CYCLE_PLUS_RPM_IDLE_MODEL" -> "Histórico + marcha lenta estimada por RPM"
    "HISTORICAL_CYCLE" -> "Histórico de consumo"
    "RPM_IDLE_MODEL_ONLY" -> "Marcha lenta estimada por RPM"
    "UNAVAILABLE", null, "" -> "Dados insuficientes"
    else -> method
}

@Composable
private fun rememberTripDateFormat(): SimpleDateFormat =
    androidx.compose.runtime.remember { SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale("pt", "BR")) }
