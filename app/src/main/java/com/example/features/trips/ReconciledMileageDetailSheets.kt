package com.example.features.trips

import android.view.Gravity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.core.util.Formatters
import com.example.domain.model.MileageAnomalySeverity
import com.example.domain.model.MileageAnomalyType
import com.example.domain.model.MileageCheckpoint
import com.example.domain.model.MileageCheckpointSource
import com.example.domain.model.MileageReconciliationAnomaly
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.ReconciledMileageInterval
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.WorkMileageSegment
import com.example.ui.animations.autovexPressScale
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.blendDarkCrystalTint
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.abs

sealed interface ReconciledMileageSheetTarget {
    data object Personal : ReconciledMileageSheetTarget
    data object Work : ReconciledMileageSheetTarget
    data class Interval(val intervalIndex: Int) : ReconciledMileageSheetTarget
}

internal enum class WorkSegmentClassification(val label: String) {
    COMPLETE("Completo"),
    CLIPPED("Recortado"),
    IN_PROGRESS_INTERVAL("Em andamento")
}

internal data class WorkSegmentDisplayModel(
    val interval: ReconciledMileageInterval,
    val segment: WorkMileageSegment,
    val classification: WorkSegmentClassification,
    val isClipped: Boolean,
    val isMergedMultipleTrips: Boolean,
    val clipDetailText: String?
)

internal object ReconciledMileageDetailHelper {

    private const val EPS = 1e-4

    fun formatPeriodLabel(filterState: TripFilterState): String {
        return if (filterState.period == TripPeriodFilter.CUSTOM &&
            filterState.customStartMs != null &&
            filterState.customEndMs != null
        ) {
            "Personalizado (${Formatters.formatShortDate(filterState.customStartMs)} – ${Formatters.formatShortDate(filterState.customEndMs)})"
        } else {
            filterState.period.label
        }
    }

    fun formatOdometerOrUnavailable(odometerKm: Double?): String {
        return if (odometerKm != null && odometerKm.isFinite() && odometerKm >= 0.0) {
            "${Formatters.formatNumber(odometerKm, 1)} km"
        } else {
            "Odômetro indisponível"
        }
    }

    fun formatTimestampOrUnavailable(timestampMs: Long?): String {
        return if (timestampMs != null && timestampMs > 0L) {
            Formatters.formatDate(timestampMs)
        } else {
            "Data e hora indisponíveis"
        }
    }

    fun checkpointSourceLabel(source: MileageCheckpointSource): String = when (source) {
        MileageCheckpointSource.VEHICLE_INITIAL -> "Odômetro inicial do veículo"
        MileageCheckpointSource.FUEL_FULL -> "Abastecimento (Tanque Cheio)"
        MileageCheckpointSource.FUEL_PARTIAL -> "Abastecimento (Parcial)"
        MileageCheckpointSource.MAINTENANCE_ANCHOR -> "Manutenção concluída"
        MileageCheckpointSource.VEHICLE_CURRENT -> "Odômetro atual do veículo"
    }

    fun checkpointOriginIdLabel(checkpoint: MileageCheckpoint): String {
        val id = checkpoint.sourceRecordId
        return when (checkpoint.source) {
            MileageCheckpointSource.FUEL_FULL,
            MileageCheckpointSource.FUEL_PARTIAL ->
                if (id != null && id > 0L) "Abastecimento #$id" else "ID do abastecimento indisponível"
            MileageCheckpointSource.MAINTENANCE_ANCHOR ->
                if (id != null && id > 0L) "Manutenção #$id" else "ID da manutenção indisponível"
            MileageCheckpointSource.VEHICLE_INITIAL ->
                if (id != null && id > 0L) "Cadastro do veículo #$id" else "Referência inicial do veículo (sem registro externo)"
            MileageCheckpointSource.VEHICLE_CURRENT ->
                if (id != null && id > 0L) "Leitura do veículo #$id" else "Leitura atual do veículo (intervalo em aberto)"
        }
    }

    fun automaticResidualPersonalKm(personalKm: Double, explicitPersonalTripsKm: Double): Double {
        if (!personalKm.isFinite()) return 0.0
        val explicit = if (explicitPersonalTripsKm.isFinite()) explicitPersonalTripsKm.coerceAtLeast(0.0) else 0.0
        return (personalKm - explicit).coerceAtLeast(0.0)
    }

    fun classifyWorkSegment(
        interval: ReconciledMileageInterval,
        segment: WorkMileageSegment,
        enrichedById: Map<Long, TripEnrichedItem>,
        filterState: TripFilterState
    ): WorkSegmentDisplayModel {
        val associatedTrips = segment.tripIds.mapNotNull { enrichedById[it]?.trip }
        val isMerged = segment.tripIds.size > 1

        var isClipped = false
        var clipDetail: String? = null

        if (associatedTrips.size == 1 && segment.tripIds.size == 1) {
            val trip = associatedTrips.first()
            val endOdo = trip.endOdometer
            if (endOdo != null && endOdo.isFinite() && trip.startOdometer.isFinite()) {
                val rawTripKm = (endOdo - trip.startOdometer).coerceAtLeast(0.0)
                val startTrimmed = segment.startOdometer > trip.startOdometer + EPS
                val endTrimmed = segment.endOdometer < endOdo - EPS
                val kmTrimmed = segment.clippedKm < rawTripKm - EPS
                if (startTrimmed || endTrimmed || kmTrimmed) {
                    isClipped = true
                    val reason = if (filterState.period != TripPeriodFilter.ALL) {
                        "Recortado pelos limites do período/intervalo"
                    } else {
                        "Recortado pelos limites do intervalo de odômetro"
                    }
                    clipDetail = "$reason (${Formatters.formatNumber(segment.clippedKm, 1)} km de ${Formatters.formatNumber(rawTripKm, 1)} km originais)."
                }
            }
        } else if (associatedTrips.isNotEmpty()) {
            val minRawStart = associatedTrips.minOf { it.startOdometer }
            val maxRawEnd = associatedTrips.mapNotNull { it.endOdometer }.maxOrNull()
            if (maxRawEnd != null &&
                (segment.startOdometer > minRawStart + EPS || segment.endOdometer < maxRawEnd - EPS)
            ) {
                isClipped = true
                clipDetail = "Segmento unificado recortado nos limites do intervalo (${Formatters.formatNumber(segment.startOdometer, 1)}–${Formatters.formatNumber(segment.endOdometer, 1)} km)."
            }
        }

        val classification = when {
            isClipped -> WorkSegmentClassification.CLIPPED
            interval.isOpenCurrentInterval -> WorkSegmentClassification.IN_PROGRESS_INTERVAL
            else -> WorkSegmentClassification.COMPLETE
        }

        return WorkSegmentDisplayModel(
            interval = interval,
            segment = segment,
            classification = classification,
            isClipped = isClipped,
            isMergedMultipleTrips = isMerged,
            clipDetailText = clipDetail
        )
    }

    fun anomaliesForInterval(
        interval: ReconciledMileageInterval,
        allAnomalies: List<MileageReconciliationAnomaly>
    ): List<MileageReconciliationAnomaly> {
        if (allAnomalies.isEmpty()) return emptyList()
        val tripIds = interval.workSegments.flatMap { it.tripIds }.toSet()
        val fuelIds = buildSet {
            if (interval.startCheckpoint.source == MileageCheckpointSource.FUEL_FULL ||
                interval.startCheckpoint.source == MileageCheckpointSource.FUEL_PARTIAL
            ) {
                interval.startCheckpoint.sourceRecordId?.let { add(it) }
            }
            if (interval.endCheckpoint.source == MileageCheckpointSource.FUEL_FULL ||
                interval.endCheckpoint.source == MileageCheckpointSource.FUEL_PARTIAL
            ) {
                interval.endCheckpoint.sourceRecordId?.let { add(it) }
            }
        }
        val maintIds = buildSet {
            if (interval.startCheckpoint.source == MileageCheckpointSource.MAINTENANCE_ANCHOR) {
                interval.startCheckpoint.sourceRecordId?.let { add(it) }
            }
            if (interval.endCheckpoint.source == MileageCheckpointSource.MAINTENANCE_ANCHOR) {
                interval.endCheckpoint.sourceRecordId?.let { add(it) }
            }
        }

        return allAnomalies.filter { anomaly ->
            val matchesTrip = anomaly.tripIds.any { it in tripIds }
            val matchesFuel = anomaly.fuelEntryIds.any { it in fuelIds }
            val matchesMaint = anomaly.maintenanceEntryIds.any { it in maintIds }
            val isUnscopedInconsistent = anomaly.type == MileageAnomalyType.INCONSISTENT_INTERVAL &&
                anomaly.tripIds.isEmpty() &&
                anomaly.fuelEntryIds.isEmpty() &&
                anomaly.maintenanceEntryIds.isEmpty()
            matchesTrip || matchesFuel || matchesMaint || isUnscopedInconsistent
        }
    }

    fun describeIntervalClipping(
        interval: ReconciledMileageInterval,
        segmentModels: List<WorkSegmentDisplayModel>,
        filterState: TripFilterState
    ): List<String> {
        val notes = mutableListOf<String>()
        if (filterState.period != TripPeriodFilter.ALL) {
            val (rangeStart, rangeEnd) = TripAnalyticsEngine.resolvePeriodBounds(
                period = filterState.period,
                customStartMs = filterState.customStartMs,
                customEndMs = filterState.customEndMs
            )
            if (interval.startTimestampMs > 0L && rangeStart != null && rangeStart > 0L && interval.startTimestampMs < rangeStart) {
                notes.add(
                    "Recorte temporal ativo (${formatPeriodLabel(filterState)}): o marco inicial anterior ao período foi preservado como referência de odômetro sem duplicar quilômetros."
                )
            } else if (interval.endTimestampMs > 0L && rangeEnd != null && rangeEnd < Long.MAX_VALUE && interval.endTimestampMs > rangeEnd) {
                notes.add(
                    "Recorte temporal ativo (${formatPeriodLabel(filterState)}): o marco final ultrapassa a janela filtrada."
                )
            } else {
                notes.add("Intervalo enquadrado no recorte temporal: ${formatPeriodLabel(filterState)}.")
            }
        }
        val clippedCount = segmentModels.count { it.isClipped }
        if (clippedCount > 0) {
            notes.add(
                "$clippedCount segmento(s) de trabalho sofreram recorte odométrico nos limites ${Formatters.formatNumber(interval.startOdometer, 1)}–${Formatters.formatNumber(interval.endOdometer, 1)} km."
            )
        }
        if (interval.isOpenCurrentInterval) {
            notes.add("Intervalo em andamento: fechado temporariamente no odômetro atual do veículo, aguardando próximo marco.")
        }
        return notes
    }
}

@Composable
fun ReconciledMileageDetailSheetHost(
    target: ReconciledMileageSheetTarget,
    reconciliation: MileageReconciliationResult?,
    filterState: TripFilterState,
    enrichedById: Map<Long, TripEnrichedItem>,
    canNavigateBackToParent: Boolean,
    onNavigateBackToParent: () -> Unit,
    onSelectInterval: (Int) -> Unit,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val periodLabel = remember(filterState) { ReconciledMileageDetailHelper.formatPeriodLabel(filterState) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val dialogWindowProvider = LocalView.current.parent as? DialogWindowProvider
        SideEffect {
            runCatching {
                dialogWindowProvider?.window?.setGravity(Gravity.BOTTOM)
            }
        }
        BackHandler(onBack = {
            if (canNavigateBackToParent) onNavigateBackToParent() else onDismiss()
        })

        Surface(
            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
            color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.14f, alpha = 0.97f),
            border = BorderStroke(1.dp, fuelTheme.highlight.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .heightIn(max = 640.dp)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                blendDarkCrystalTint(fuelTheme.primary, mix = 0.22f, alpha = 0.42f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Alça visual de Bottom Sheet
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 40.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(TextMuted.copy(alpha = 0.65f))
                )
                Spacer(Modifier.height(10.dp))

                if (reconciliation == null || !reconciliation.hasReliableBaseline) {
                    NoReliableBaselineSheetContent(
                        reconciliation = reconciliation,
                        periodLabel = periodLabel,
                        onDismiss = onDismiss
                    )
                } else {
                    when (target) {
                        ReconciledMileageSheetTarget.Personal -> PersonalReconciledSheetContent(
                            reconciliation = reconciliation,
                            periodLabel = periodLabel,
                            onSelectInterval = onSelectInterval,
                            onDismiss = onDismiss
                        )
                        ReconciledMileageSheetTarget.Work -> WorkReconciledSheetContent(
                            reconciliation = reconciliation,
                            filterState = filterState,
                            periodLabel = periodLabel,
                            enrichedById = enrichedById,
                            onSelectInterval = onSelectInterval,
                            onOpenTripDetail = onOpenTripDetail,
                            onDismiss = onDismiss
                        )
                        is ReconciledMileageSheetTarget.Interval -> {
                            val interval = reconciliation.intervals.firstOrNull { it.index == target.intervalIndex }
                            IntervalReconciledSheetContent(
                                interval = interval,
                                requestedIndex = target.intervalIndex,
                                reconciliation = reconciliation,
                                filterState = filterState,
                                periodLabel = periodLabel,
                                enrichedById = enrichedById,
                                canNavigateBackToParent = canNavigateBackToParent,
                                onNavigateBackToParent = onNavigateBackToParent,
                                onOpenTripDetail = onOpenTripDetail,
                                onDismiss = onDismiss
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeaderRow(
    title: String,
    subtitle: String,
    accent: Color,
    showBackButton: Boolean = false,
    onBack: () -> Unit = {},
    onDismiss: () -> Unit,
    headerTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBackButton) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("btn_sheet_back_parent")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Voltar ao detalhamento anterior",
                    tint = TextPrimary
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .semantics(mergeDescendants = true) {}
                .testTag(headerTag)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextSecondary,
                    fontSize = 10.5.sp
                )
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("btn_close_reconciled_sheet")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Fechar detalhamento",
                tint = TextPrimary
            )
        }
    }
}

@Composable
private fun NoReliableBaselineSheetContent(
    reconciliation: MileageReconciliationResult?,
    periodLabel: String,
    onDismiss: () -> Unit
) {
    val warningColor = Color(0xFFFFB300)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheet_no_reliable_baseline"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SheetHeaderRow(
            title = "BASELINE DE ODÔMETRO INDISPONÍVEL",
            subtitle = "Período: $periodLabel",
            accent = warningColor,
            onDismiss = onDismiss,
            headerTag = "sheet_no_baseline_header"
        )
        HorizontalDivider(color = Color(0x33FFFFFF))
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = warningColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, warningColor.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Aviso de ausência de baseline",
                    tint = warningColor,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Sem baseline confiável de odômetro neste período",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = "Não é possível apresentar quilometragem reconciliada definitiva sem ao menos dois marcos válidos de odômetro. Nenhum checkpoint, intervalo ou quilômetro foi fabricado.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }
        }

        val baselineAnomalies = reconciliation?.anomalies.orEmpty()
        if (baselineAnomalies.isNotEmpty()) {
            baselineAnomalies.take(3).forEach { anomaly ->
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = anomaly.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = anomaly.description,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }

        AutovexGlassActionButton(
            text = "FECHAR",
            onClick = onDismiss,
            accentColor = warningColor,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            testTag = "btn_no_baseline_close"
        )
    }
}

@Composable
private fun PersonalReconciledSheetContent(
    reconciliation: MileageReconciliationResult,
    periodLabel: String,
    onSelectInterval: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val personalColor = Color(0xFFDCE8F8)
    val autoResidualKm = remember(reconciliation) {
        ReconciledMileageDetailHelper.automaticResidualPersonalKm(
            personalKm = reconciliation.personalKm,
            explicitPersonalTripsKm = reconciliation.explicitPersonalTripsKm
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheet_reconciled_personal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SheetHeaderRow(
            title = "DETALHAMENTO PESSOAL",
            subtitle = "Período: $periodLabel • ${reconciliation.intervals.size} intervalo(s)",
            accent = personalColor,
            onDismiss = onDismiss,
            headerTag = "sheet_personal_header"
        )
        HorizontalDivider(color = Color(0x33FFFFFF))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("sheet_personal_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "personal_hero_kpis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetMetricTile(
                        label = "PESSOAL RECONCILIADO",
                        value = "${Formatters.formatNumber(reconciliation.personalKm, 1)} km",
                        accent = personalColor,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_personal_total_km"
                    )
                    SheetMetricTile(
                        label = "PARTICIPAÇÃO NO TOTAL",
                        value = "${Formatters.formatNumber(reconciliation.personalPercentage, 1)}%",
                        subtitle = "de ${Formatters.formatNumber(reconciliation.totalKm, 1)} km",
                        accent = personalColor,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_personal_share_pct"
                    )
                }
            }

            item(key = "personal_composition") {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "COMPOSIÇÃO PESSOAL (SEM DUPLICAÇÃO)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Pessoal automático residual:",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                            Text(
                                text = "${Formatters.formatNumber(autoResidualKm, 1)} km",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                ),
                                modifier = Modifier.testTag("sheet_personal_auto_residual_km")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Viagens pessoais registradas (${reconciliation.explicitPersonalTripsCount}):",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                            )
                            Text(
                                text = "${Formatters.formatNumber(reconciliation.explicitPersonalTripsKm, 1)} km",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = OrbitronFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                    color = personalColor
                                ),
                                modifier = Modifier.testTag("sheet_personal_explicit_km")
                            )
                        }
                        Text(
                            text = "As viagens pessoais registradas já estão contidas no total pessoal reconciliado (${Formatters.formatNumber(reconciliation.personalKm, 1)} km) e não são somadas novamente.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TextMuted,
                                fontSize = 10.sp
                            ),
                            modifier = Modifier.testTag("sheet_personal_no_double_count_note")
                        )
                    }
                }
            }

            item(key = "personal_intervals_title") {
                Text(
                    text = "ORIGEM POR INTERVALO (${reconciliation.intervals.size}) — TOQUE PARA DETALHAR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
            }

            if (reconciliation.intervals.isEmpty()) {
                item(key = "personal_intervals_empty") {
                    SheetEmptyHint("Nenhum intervalo reconciliado disponível neste período.")
                }
            } else {
                items(
                    items = reconciliation.intervals,
                    key = { "personal_interval_${it.index}" }
                ) { interval ->
                    val intervalResidual = ReconciledMileageDetailHelper.automaticResidualPersonalKm(
                        personalKm = interval.personalKm,
                        explicitPersonalTripsKm = interval.explicitPersonalTripsKm
                    )
                    IntervalOriginCard(
                        interval = interval,
                        primaryHighlight = "${Formatters.formatNumber(interval.personalKm, 1)} km pessoal",
                        secondaryHighlight = if (interval.explicitPersonalTripsKm > 0.0) {
                            "Automático residual: ${Formatters.formatNumber(intervalResidual, 1)} km • Explícito: ${Formatters.formatNumber(interval.explicitPersonalTripsKm, 1)} km"
                        } else {
                            "100% automático residual (sem viagem pessoal registrada)"
                        },
                        accent = personalColor,
                        onClick = { onSelectInterval(interval.index) },
                        testTag = "sheet_personal_interval_${interval.index}"
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkReconciledSheetContent(
    reconciliation: MileageReconciliationResult,
    filterState: TripFilterState,
    periodLabel: String,
    enrichedById: Map<Long, TripEnrichedItem>,
    onSelectInterval: (Int) -> Unit,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val workColor = fuelTheme.primary

    val segmentModels = remember(reconciliation, enrichedById, filterState) {
        reconciliation.intervals.flatMap { interval ->
            interval.workSegments.map { seg ->
                ReconciledMileageDetailHelper.classifyWorkSegment(
                    interval = interval,
                    segment = seg,
                    enrichedById = enrichedById,
                    filterState = filterState
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheet_reconciled_work"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SheetHeaderRow(
            title = "DETALHAMENTO TRABALHO",
            subtitle = "Período: $periodLabel • ${reconciliation.validWorkTripsCount} viagem(ns) válida(s)",
            accent = workColor,
            onDismiss = onDismiss,
            headerTag = "sheet_work_header"
        )
        HorizontalDivider(color = Color(0x33FFFFFF))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("sheet_work_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "work_hero_kpis") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SheetMetricTile(
                        label = "TRABALHO RECONCILIADO",
                        value = "${Formatters.formatNumber(reconciliation.workKm, 1)} km",
                        accent = workColor,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_work_total_km"
                    )
                    SheetMetricTile(
                        label = "PARTICIPAÇÃO NO TOTAL",
                        value = "${Formatters.formatNumber(reconciliation.workPercentage, 1)}%",
                        subtitle = "de ${Formatters.formatNumber(reconciliation.totalKm, 1)} km",
                        accent = workColor,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_work_share_pct"
                    )
                }
            }

            if (reconciliation.inProgressTripsCount > 0) {
                item(key = "work_in_progress_notice") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFFB300).copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, Color(0xFFFFB300).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sheet_work_in_progress_notice")
                    ) {
                        Text(
                            text = "${reconciliation.inProgressTripsCount} deslocamento(s) em andamento não são contabilizados como Trabalho até serem finalizados.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFFFB300),
                                fontSize = 10.5.sp
                            ),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }

            item(key = "work_segments_header") {
                Text(
                    text = "SEGMENTOS E VIAGENS DE TRABALHO (${segmentModels.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
            }

            if (segmentModels.isEmpty()) {
                item(key = "work_segments_empty") {
                    SheetEmptyHint("Nenhum segmento de trabalho finalizado no período selecionado.")
                }
            } else {
                items(
                    items = segmentModels,
                    key = { model ->
                        "work_seg_${model.interval.index}_${model.segment.tripIds.joinToString("_")}_${model.segment.startOdometer}"
                    }
                ) { model ->
                    WorkSegmentDetailCard(
                        model = model,
                        enrichedById = enrichedById,
                        accent = workColor,
                        onOpenTripDetail = onOpenTripDetail,
                        onOpenInterval = { onSelectInterval(model.interval.index) }
                    )
                }
            }

            item(key = "work_non_financial_note") {
                Text(
                    text = "Detalhamento exclusivamente de quilometragem reconciliada; valores financeiros e reembolsos permanecem inalterados.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TextMuted,
                        fontSize = 9.5.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun IntervalReconciledSheetContent(
    interval: ReconciledMileageInterval?,
    requestedIndex: Int,
    reconciliation: MileageReconciliationResult,
    filterState: TripFilterState,
    periodLabel: String,
    enrichedById: Map<Long, TripEnrichedItem>,
    canNavigateBackToParent: Boolean,
    onNavigateBackToParent: () -> Unit,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    onDismiss: () -> Unit
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val accent = fuelTheme.highlight

    if (interval == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sheet_reconciled_interval_unavailable"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SheetHeaderRow(
                title = "INTERVALO #$requestedIndex",
                subtitle = "Período: $periodLabel",
                accent = accent,
                showBackButton = canNavigateBackToParent,
                onBack = onNavigateBackToParent,
                onDismiss = onDismiss,
                headerTag = "sheet_interval_header"
            )
            HorizontalDivider(color = Color(0x33FFFFFF))
            SheetEmptyHint("O intervalo #$requestedIndex não faz parte do período selecionado ($periodLabel).")
            AutovexGlassActionButton(
                text = "FECHAR",
                onClick = onDismiss,
                accentColor = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            )
        }
        return
    }

    val segmentModels = remember(interval, enrichedById, filterState) {
        interval.workSegments.map { seg ->
            ReconciledMileageDetailHelper.classifyWorkSegment(
                interval = interval,
                segment = seg,
                enrichedById = enrichedById,
                filterState = filterState
            )
        }
    }
    val intervalAnomalies = remember(interval, reconciliation.anomalies) {
        ReconciledMileageDetailHelper.anomaliesForInterval(interval, reconciliation.anomalies)
    }
    val clippingNotes = remember(interval, segmentModels, filterState) {
        ReconciledMileageDetailHelper.describeIntervalClipping(interval, segmentModels, filterState)
    }
    val autoResidualKm = ReconciledMileageDetailHelper.automaticResidualPersonalKm(
        personalKm = interval.personalKm,
        explicitPersonalTripsKm = interval.explicitPersonalTripsKm
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheet_reconciled_interval"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SheetHeaderRow(
            title = "INTERVALO RECONCILIADO #${interval.index}",
            subtitle = buildString {
                append("Período: $periodLabel")
                if (interval.isOpenCurrentInterval) append(" • EM ANDAMENTO")
            },
            accent = accent,
            showBackButton = canNavigateBackToParent,
            onBack = onNavigateBackToParent,
            onDismiss = onDismiss,
            headerTag = "sheet_interval_header"
        )
        HorizontalDivider(color = Color(0x33FFFFFF))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .testTag("sheet_interval_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "interval_odometer_totals") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SheetMetricTile(
                        label = "TOTAL",
                        value = "${Formatters.formatNumber(interval.totalKm, 1)} km",
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_interval_total_km"
                    )
                    SheetMetricTile(
                        label = "TRABALHO",
                        value = "${Formatters.formatNumber(interval.workKm, 1)} km",
                        accent = fuelTheme.primary,
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_interval_work_km"
                    )
                    SheetMetricTile(
                        label = "PESSOAL",
                        value = "${Formatters.formatNumber(interval.personalKm, 1)} km",
                        accent = Color(0xFFDCE8F8),
                        modifier = Modifier.weight(1f),
                        testTag = "sheet_interval_personal_km"
                    )
                }
            }

            item(key = "interval_checkpoints") {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_interval_checkpoints_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "MARCOS DE ODÔMETRO E ORIGEM",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary,
                                fontSize = 10.sp
                            )
                        )
                        CheckpointDetailBlock(
                            roleLabel = "CHECKPOINT INICIAL",
                            checkpoint = interval.startCheckpoint,
                            odometerKm = interval.startOdometer,
                            timestampMs = interval.startTimestampMs,
                            odoTag = "sheet_interval_start_odo",
                            timeTag = "sheet_interval_start_time",
                            sourceTag = "sheet_interval_start_source"
                        )
                        HorizontalDivider(color = Color(0x22FFFFFF))
                        CheckpointDetailBlock(
                            roleLabel = if (interval.isOpenCurrentInterval) "CHECKPOINT FINAL (EM ANDAMENTO)" else "CHECKPOINT FINAL",
                            checkpoint = interval.endCheckpoint,
                            odometerKm = interval.endOdometer,
                            timestampMs = interval.endTimestampMs,
                            odoTag = "sheet_interval_end_odo",
                            timeTag = "sheet_interval_end_time",
                            sourceTag = "sheet_interval_end_source"
                        )
                    }
                }
            }

            item(key = "interval_personal_breakdown") {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "COMPOSIÇÃO PESSOAL DO INTERVALO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                        Text(
                            text = "Automático residual: ${Formatters.formatNumber(autoResidualKm, 1)} km • Viagens pessoais explícitas: ${Formatters.formatNumber(interval.explicitPersonalTripsKm, 1)} km (inclusas sem soma dupla).",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextPrimary,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }

            item(key = "interval_clipping_info") {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_interval_clipping_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "RECORTE TEMPORAL / ODOMÉTRICO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                        if (clippingNotes.isEmpty()) {
                            Text(
                                text = "Intervalo completo sem recorte temporal ou odométrico.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextPrimary,
                                    fontSize = 11.sp
                                )
                            )
                        } else {
                            clippingNotes.forEach { note ->
                                Text(
                                    text = "• $note",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextPrimary,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            item(key = "interval_work_trips_title") {
                Text(
                    text = "VIAGENS DE TRABALHO ASSOCIADAS (${segmentModels.size} segmento(s))",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TextSecondary,
                        fontSize = 9.5.sp
                    )
                )
            }

            if (segmentModels.isEmpty()) {
                item(key = "interval_work_trips_empty") {
                    SheetEmptyHint("Nenhuma viagem de trabalho associada a este intervalo — 100% classificado como pessoal.")
                }
            } else {
                items(
                    items = segmentModels,
                    key = { model ->
                        "interval_seg_${model.segment.tripIds.joinToString("_")}_${model.segment.startOdometer}"
                    }
                ) { model ->
                    WorkSegmentDetailCard(
                        model = model,
                        enrichedById = enrichedById,
                        accent = fuelTheme.primary,
                        onOpenTripDetail = onOpenTripDetail,
                        onOpenInterval = null
                    )
                }
            }

            item(key = "interval_anomalies_section") {
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 10.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics(mergeDescendants = true) {}
                        .testTag("sheet_interval_anomalies")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "ANOMALIAS RELACIONADAS (${intervalAnomalies.size})",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (intervalAnomalies.isNotEmpty()) Color(0xFFFFB300) else TextSecondary,
                                fontSize = 9.5.sp
                            )
                        )
                        if (intervalAnomalies.isEmpty()) {
                            Text(
                                text = "Nenhuma anomalia relacionada a este intervalo.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            )
                        } else {
                            intervalAnomalies.forEach { anomaly ->
                                val sevColor = when (anomaly.severity) {
                                    MileageAnomalySeverity.ERROR -> Color(0xFFFF5252)
                                    MileageAnomalySeverity.WARNING -> Color(0xFFFFB300)
                                    MileageAnomalySeverity.INFO -> Color(0xFF4FC3F7)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "[${anomaly.severity.name}] ${anomaly.title}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = sevColor
                                        )
                                    )
                                    Text(
                                        text = anomaly.description,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckpointDetailBlock(
    roleLabel: String,
    checkpoint: MileageCheckpoint,
    odometerKm: Double,
    timestampMs: Long,
    odoTag: String,
    timeTag: String,
    sourceTag: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = roleLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                color = TextMuted,
                fontSize = 9.sp
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ReconciledMileageDetailHelper.formatOdometerOrUnavailable(odometerKm),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = OrbitronFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                ),
                modifier = Modifier.testTag(odoTag)
            )
            Text(
                text = ReconciledMileageDetailHelper.formatTimestampOrUnavailable(timestampMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TextSecondary,
                    fontSize = 10.sp
                ),
                modifier = Modifier.testTag(timeTag)
            )
        }
        Text(
            text = "${ReconciledMileageDetailHelper.checkpointSourceLabel(checkpoint.source)} • ${ReconciledMileageDetailHelper.checkpointOriginIdLabel(checkpoint)}",
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 10.5.sp
            ),
            modifier = Modifier.testTag(sourceTag)
        )
    }
}

@Composable
private fun IntervalOriginCard(
    interval: ReconciledMileageInterval,
    primaryHighlight: String,
    secondaryHighlight: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val interactionSource = remember(testTag) { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.20f, alpha = 0.72f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .autovexPressScale(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = accent.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Intervalo #${interval.index}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    )
                    if (interval.isOpenCurrentInterval) {
                        StatusChipBadge("EM ANDAMENTO", Color(0xFFFFB300))
                    }
                }
                Text(
                    text = primaryHighlight,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                )
            }
            Text(
                text = "${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(interval.startOdometer)} → ${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(interval.endOdometer)} (Total: ${Formatters.formatNumber(interval.totalKm, 1)} km)",
                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontSize = 11.sp)
            )
            Text(
                text = "${ReconciledMileageDetailHelper.checkpointSourceLabel(interval.startCheckpoint.source)} → ${ReconciledMileageDetailHelper.checkpointSourceLabel(interval.endCheckpoint.source)}",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
            )
            Text(
                text = secondaryHighlight,
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 10.sp)
            )
        }
    }
}

@Composable
private fun WorkSegmentDetailCard(
    model: WorkSegmentDisplayModel,
    enrichedById: Map<Long, TripEnrichedItem>,
    accent: Color,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    onOpenInterval: (() -> Unit)?
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val seg = model.segment
    val badgeColor = when (model.classification) {
        WorkSegmentClassification.CLIPPED -> Color(0xFFFFB300)
        WorkSegmentClassification.IN_PROGRESS_INTERVAL -> Color(0xFF4FC3F7)
        WorkSegmentClassification.COMPLETE -> Color(0xFF4CAF50)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.20f, alpha = 0.72f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.48f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("work_segment_card_${model.interval.index}_${seg.tripIds.joinToString("_")}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChipBadge(model.classification.label.uppercase(), badgeColor)
                    if (model.interval.isOpenCurrentInterval && model.classification != WorkSegmentClassification.IN_PROGRESS_INTERVAL) {
                        StatusChipBadge("INTERVALO EM ANDAMENTO", Color(0xFF4FC3F7))
                    }
                    if (model.isMergedMultipleTrips) {
                        StatusChipBadge("UNIÃO (${seg.tripIds.size})", accent)
                    }
                }
                Text(
                    text = "${Formatters.formatNumber(seg.clippedKm, 1)} km",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = OrbitronFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                )
            }

            Text(
                text = "Trecho considerado: ${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(seg.startOdometer)} → ${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(seg.endOdometer)} (Intervalo #${model.interval.index})",
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
            )

            model.clipDetailText?.let { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0xFFFFB300),
                        fontSize = 10.sp
                    )
                )
            }

            if (seg.tripIds.isEmpty()) {
                Text(
                    text = "Identificação da viagem indisponível.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextMuted, fontSize = 11.sp)
                )
            } else {
                seg.tripIds.forEach { tripId ->
                    val enriched = enrichedById[tripId]
                    if (enriched != null) {
                        val trip = enriched.trip
                        val tripInteraction = remember(tripId) { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Black.copy(alpha = 0.28f),
                            border = BorderStroke(0.6.dp, Color(0x28FFFFFF)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable(
                                    interactionSource = tripInteraction,
                                    indication = ripple(color = accent.copy(alpha = 0.35f))
                                ) { onOpenTripDetail(enriched) }
                                .testTag("sheet_work_trip_item_$tripId")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Viagem #${trip.id} • ${trip.origin.ifBlank { "Origem indisponível" }} → ${trip.destination.ifBlank { "Destino indisponível" }}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Text(
                                    text = "${ReconciledMileageDetailHelper.formatTimestampOrUnavailable(trip.startTimestamp)} • Original: ${Formatters.formatNumber(enriched.distanceKm, 1)} km (${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(trip.startOdometer)}–${ReconciledMileageDetailHelper.formatOdometerOrUnavailable(trip.endOdometer)})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 9.5.sp
                                    )
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Viagem #$tripId — dados detalhados indisponíveis no registro atual.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextMuted,
                                fontSize = 11.sp
                            ),
                            modifier = Modifier.testTag("sheet_work_trip_missing_$tripId")
                        )
                    }
                }
            }

            if (onOpenInterval != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AutovexGlassActionButton(
                        text = "VER INTERVALO #${model.interval.index}",
                        onClick = onOpenInterval,
                        accentColor = accent,
                        minHeight = 40.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        testTag = "btn_open_interval_from_work_${model.interval.index}"
                    )
                }
            }
        }
    }
}

@Composable
private fun SheetMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    testTag: String
) {
    val fuelTheme = LocalFuelVisualTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = blendDarkCrystalTint(fuelTheme.primary, mix = 0.22f, alpha = 0.78f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontSize = 8.5.sp,
                    color = TextMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        color = TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StatusChipBadge(
    label: String,
    color: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.18f),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.65f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = RajdhaniFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                color = color
            ),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SheetEmptyHint(message: String) {
    AutovexInsetField(
        cutCornerSize = 0.dp,
        cornerRadius = 10.dp,
        contentPadding = PaddingValues(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(
                color = TextSecondary,
                fontSize = 11.5.sp
            )
        )
    }
}
