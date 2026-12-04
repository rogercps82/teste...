package com.example.features.tolls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.util.Formatters
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollTripCandidate
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusGreen
import com.example.ui.theme.StatusRed
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TollAssociateTripDialog(
    state: ManualTollTripAssociationUiState,
    onDismiss: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleShowOnlySuggestions: (Boolean) -> Unit,
    onSelectTrip: (Long) -> Unit,
    onRequestConfirm: () -> Unit
) {
    val toll = state.targetToll ?: return
    val fuelTheme = LocalFuelVisualTheme.current
    val suggestions = state.filteredSuggestions
    val otherTrips = state.filteredOtherTrips

    AutovexDialog(
        onDismissRequest = onDismiss,
        title = "ASSOCIAR VIAGEM",
        subtitle = "Selecione manualmente a viagem correspondente ao pedágio",
        icon = Icons.Filled.Link,
        confirmText = "CONTINUAR",
        onConfirm = onRequestConfirm,
        confirmEnabled = state.selectedTripId != null && !state.isSaving,
        dismissText = "CANCELAR",
        onDismiss = onDismiss,
        dismissEnabled = !state.isSaving,
        accentColor = fuelTheme.primary,
        testTag = "dialog_associate_toll_trip",
        confirmButtonTestTag = "btn_continue_associate_trip",
        dismissButtonTestTag = "btn_cancel_associate_trip"
    ) {
        TollSummaryCavityBlock(
            toll = toll,
            accentColor = fuelTheme.primary
        )

        AutovexInsetSearchField(
            value = state.searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = "Buscar por origem, destino ou data...",
            testTag = "input_search_associate_trip",
            clearButtonTestTag = "btn_clear_search_associate_trip"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AutovexRaisedButton(
                onClick = { onToggleShowOnlySuggestions(false) },
                isSelected = !state.showOnlySuggestions,
                accentColor = fuelTheme.primary,
                cutCornerSize = 6.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f),
                testTag = "tab_all_trips_association"
            ) {
                Text(
                    text = "TODAS AS VIAGENS (${state.allTripsCount})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (!state.showOnlySuggestions) TextPrimary else TextSecondary,
                        fontSize = 10.5.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            AutovexRaisedButton(
                onClick = { onToggleShowOnlySuggestions(true) },
                isSelected = state.showOnlySuggestions,
                accentColor = fuelTheme.highlight,
                cutCornerSize = 6.dp,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
                modifier = Modifier.weight(1f),
                testTag = "tab_suggested_trips_association"
            ) {
                Text(
                    text = "SUGESTÕES (${state.suggestionsCount})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (state.showOnlySuggestions) TextPrimary else TextSecondary,
                        fontSize = 10.5.sp
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        if (state.allTripsCount == 0) {
            AutovexInsetField(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_trips_for_association"),
                cutCornerSize = 7.dp,
                accentColor = StatusAmber,
                hasAccentSeam = true,
                contentPadding = PaddingValues(12.dp)
            ) {
                Text(
                    text = "Nenhuma viagem cadastrada no aplicativo. Registre uma viagem antes de associar este pedágio.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextSecondary
                    )
                )
            }
        } else {
            if (suggestions.isNotEmpty()) {
                Text(
                    text = "SUGESTÕES COMPATÍVEIS (${suggestions.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = fuelTheme.highlight
                    ),
                    modifier = Modifier.testTag("header_suggested_trips")
                )
                suggestions.forEach { candidate ->
                    TripCandidateSelectionCard(
                        candidate = candidate,
                        isSelected = state.selectedTripId == candidate.trip.id,
                        accentColor = fuelTheme.highlight,
                        onSelect = { onSelectTrip(candidate.trip.id) }
                    )
                }
            } else {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = TextMuted,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Nenhuma sugestão automática pela data/rota deste pedágio. Você pode selecionar qualquer viagem cadastrada abaixo.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextSecondary
                        )
                    )
                }
            }

            if (!state.showOnlySuggestions && otherTrips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (suggestions.isNotEmpty()) {
                        "TODAS AS VIAGENS — DEMAIS REGISTROS (${otherTrips.size})"
                    } else {
                        "TODAS AS VIAGENS (${otherTrips.size})"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                        color = TextSecondary
                    ),
                    modifier = Modifier.testTag("header_all_other_trips")
                )
                otherTrips.forEach { candidate ->
                    TripCandidateSelectionCard(
                        candidate = candidate,
                        isSelected = state.selectedTripId == candidate.trip.id,
                        accentColor = fuelTheme.primary,
                        onSelect = { onSelectTrip(candidate.trip.id) }
                    )
                }
            }

            if (suggestions.isEmpty() && (state.showOnlySuggestions || otherTrips.isEmpty())) {
                AutovexInsetField(
                    modifier = Modifier.fillMaxWidth(),
                    cutCornerSize = 6.dp,
                    accentColor = StatusAmber,
                    hasAccentSeam = false,
                    contentPadding = PaddingValues(10.dp)
                ) {
                    Text(
                        text = if (state.searchQuery.isNotBlank()) {
                            "Nenhuma viagem encontrada para '${state.searchQuery.trim()}'."
                        } else {
                            "Nenhuma sugestão encontrada neste filtro. Toque em 'Todas as viagens' acima."
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextSecondary
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun TollConfirmTripAssociationDialog(
    state: ManualTollTripAssociationUiState,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val toll = state.targetToll ?: return
    val trip = state.selectedTrip ?: return
    val fuelTheme = LocalFuelVisualTheme.current

    AutovexDialog(
        onDismissRequest = { if (!state.isSaving) onDismiss() },
        title = "CONFIRMAR ASSOCIAÇÃO",
        subtitle = "Confira os dados antes de gravar o vínculo",
        icon = Icons.Filled.CheckCircle,
        confirmText = "CONFIRMAR ASSOCIAÇÃO",
        onConfirm = onConfirm,
        confirmEnabled = !state.isSaving,
        confirmLoading = state.isSaving,
        dismissText = "VOLTAR",
        onDismiss = onBack,
        dismissEnabled = !state.isSaving,
        accentColor = StatusGreen,
        confirmAccentColor = StatusGreen,
        testTag = "dialog_confirm_toll_trip_association",
        confirmButtonTestTag = "btn_confirm_toll_trip_association",
        dismissButtonTestTag = "btn_back_confirm_toll_trip_association"
    ) {
        TollSummaryCavityBlock(
            toll = toll,
            accentColor = fuelTheme.primary
        )

        TripSummaryCavityBlock(
            trip = trip,
            accentColor = StatusGreen
        )

        state.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
            AutovexInsetField(
                modifier = Modifier.fillMaxWidth(),
                cutCornerSize = 6.dp,
                accentColor = StatusRed,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp)
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Text(
            text = "Somente o vínculo entre este pedágio e a viagem selecionada será salvo. Data, horário, valores, quilometragem e histórico permanecem preservados.",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = InterFontFamily,
                color = TextSecondary,
                lineHeight = 16.sp
            )
        )
    }
}

@Composable
private fun TollSummaryCavityBlock(
    toll: TollEntryEntity,
    accentColor: androidx.compose.ui.graphics.Color
) {
    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("association_toll_summary"),
        cutCornerSize = 7.dp,
        accentColor = accentColor,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReceiptLong,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "PEDÁGIO • ${toll.concessionaire}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = Formatters.formatCurrency(toll.amount),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Black,
                        color = TextPrimary
                    )
                )
            }
            Text(
                text = "Data e hora: ${toll.dateText} • ${toll.timeText}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontSize = 11.sp
                )
            )
            val roadAndCity = buildString {
                append("Rodovia: ")
                append(toll.highway.ifBlank { "Não informada" })
                append(" • Município: ")
                append(toll.municipality.ifBlank { "Não informado" })
                if (toll.plaza.isNotBlank()) {
                    append(" • Praça: ")
                    append(toll.plaza)
                }
            }
            Text(
                text = roadAndCity,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 10.5.sp
                )
            )
        }
    }
}

@Composable
private fun TripSummaryCavityBlock(
    trip: TripEntryEntity,
    accentColor: androidx.compose.ui.graphics.Color
) {
    AutovexInsetField(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("association_selected_trip_summary"),
        cutCornerSize = 7.dp,
        accentColor = accentColor,
        hasAccentSeam = true,
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "VIAGEM SELECIONADA (${trip.purpose})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                )
            }
            Text(
                text = "Origem: ${trip.origin}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            )
            Text(
                text = "Destino: ${trip.destination}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            )
            Text(
                text = formatTripDateTimeLabel(trip),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            )
            val kmLabel = trip.endOdometer?.let { endKm ->
                "Distância: ${Formatters.formatKm((endKm - trip.startOdometer).coerceAtLeast(0.0))}"
            } ?: "Odômetro inicial: ${Formatters.formatKm(trip.startOdometer)}"
            Text(
                text = kmLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextMuted,
                    fontSize = 10.5.sp
                )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TripCandidateSelectionCard(
    candidate: TollTripCandidate,
    isSelected: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    onSelect: () -> Unit
) {
    val trip = candidate.trip
    val borderColor = if (isSelected) StatusGreen else accentColor

    AutovexRaisedButton(
        onClick = onSelect,
        isSelected = isSelected,
        accentColor = borderColor,
        cutCornerSize = 7.dp,
        extrudeX = 2.dp,
        extrudeY = 3.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier.fillMaxWidth(),
        testTag = "item_associate_trip_${trip.id}"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.AutoMirrored.Filled.AltRoute,
                        contentDescription = null,
                        tint = if (isSelected) StatusGreen else accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${trip.origin} → ${trip.destination}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 12.5.sp
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    color = (if (trip.purpose == "TRABALHO") accentColor else TextMuted).copy(alpha = 0.2f),
                    shape = CutCornerShape(4.dp),
                    border = BorderStroke(1.dp, (if (trip.purpose == "TRABALHO") accentColor else TextMuted).copy(alpha = 0.55f))
                ) {
                    Text(
                        text = trip.purpose,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            fontSize = 9.5.sp
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = formatTripDateTimeLabel(trip),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = InterFontFamily,
                    color = TextSecondary,
                    fontSize = 11.sp
                )
            )

            trip.endOdometer?.let { endOdo ->
                val dist = (endOdo - trip.startOdometer).coerceAtLeast(0.0)
                Text(
                    text = "Trecho: ${Formatters.formatKm(dist)} (${Formatters.formatNumber(trip.startOdometer, 0)} → ${Formatters.formatNumber(endOdo, 0)} km)",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = InterFontFamily,
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                )
            }

            if (candidate.reasons.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    candidate.reasons.forEach { reason ->
                        Surface(
                            color = accentColor.copy(alpha = 0.18f),
                            shape = CutCornerShape(4.dp),
                            border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f))
                        ) {
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = RajdhaniFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontSize = 9.5.sp
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

internal fun formatTripDateTimeLabel(trip: TripEntryEntity): String {
    val startDate = Formatters.formatShortDate(trip.startTimestamp)
    val startTime = Formatters.formatTimeOnly(trip.startTimestamp)
    val endTs = trip.endTimestamp
    return if (endTs != null) {
        val endDate = Formatters.formatShortDate(endTs)
        val endTime = Formatters.formatTimeOnly(endTs)
        if (startDate == endDate) {
            "Data: $startDate • $startTime às $endTime"
        } else {
            "Início: $startDate $startTime • Término: $endDate $endTime"
        }
    } else {
        "Início: $startDate $startTime • Em andamento"
    }
}
