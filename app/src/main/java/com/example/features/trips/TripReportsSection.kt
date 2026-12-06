package com.example.features.trips

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfModality
import com.example.core.util.Formatters
import com.example.domain.model.DetailedTripReportRow
import com.example.domain.model.GeneralTripReport
import com.example.domain.model.MileageAnomalySeverity
import com.example.domain.model.MileageAnomalyType
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.ProfessionalFinanceReport
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripEnrichedItem
import com.example.ui.components.AutovexDialog
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TripReportsSection(
    uiState: TripUiState,
    onSelectReportCategory: (TripReportCategory) -> Unit,
    onGeneratePdf: (TripPdfModality) -> Unit,
    onSavePdfToUri: (GeneratedTripPdf, android.net.Uri) -> Unit,
    onDismissGeneratedPdf: () -> Unit,
    onOpenTripDetail: (TripEnrichedItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fuelTheme = LocalFuelVisualTheme.current

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri ->
        val pdf = uiState.generatedPdf
        if (targetUri != null && pdf != null) {
            onSavePdfToUri(pdf, targetUri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .testTag("section_trip_reports"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Seletor das 3 categorias de relatório em tela
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TripReportCategory.entries.forEach { category ->
                val selected = uiState.selectedReportCategory == category
                Box(
                    modifier = Modifier
                        .opticalLiquidGlassChip(
                            isSelected = selected,
                            accentColor = fuelTheme.primary,
                            cornerRadius = 14.dp
                        )
                        .clickable { onSelectReportCategory(category) }
                        .testTag("btn_report_cat_${category.name.lowercase()}")
                ) {
                    Text(
                        text = category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (selected) TextPrimary else TextSecondary
                        ),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Prévia interativa do Relatório selecionado
        when (uiState.selectedReportCategory) {
            TripReportCategory.GERAL -> {
                uiState.generalReport?.let { report ->
                    GeneralReportPanel(
                        report = report,
                        reconciliation = uiState.filteredMileageReconciliation
                    )
                }
                ReconciledMileagePanel(
                    reconciliation = uiState.filteredMileageReconciliation,
                    panelTag = "panel_reconciled_mileage_relatorios",
                    periodLabel = uiState.filterState.period.label.takeIf { uiState.filterState.period != TripPeriodFilter.ALL }
                )
            }
            TripReportCategory.HISTORICO_DETALHADO -> {
                DetailedHistoryReportPanel(
                    rows = uiState.detailedRows,
                    enrichedTrips = uiState.filteredTrips,
                    onOpenTripDetail = onOpenTripDetail
                )
            }
            TripReportCategory.FINANCEIRO -> {
                uiState.professionalFinanceReport?.let { fin ->
                    ProfessionalFinanceReportPanel(
                        report = fin,
                        onOpenTripDetail = onOpenTripDetail
                    )
                }
            }
        }

        // Exportação Nativa em PDF (6 modalidades)
        AutovexMetallicPanel(
            modifier = Modifier.fillMaxWidth(),
            hasOrangeBottomGlow = true,
            testTag = "panel_trip_pdf_exports"
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PictureAsPdf,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "EXPORTAÇÃO DE PDFs (100% OFFLINE)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = RajdhaniFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = TextPrimary
                            )
                        )
                        Text(
                            text = "Gere documentos formatados com os filtros atuais (${uiState.filteredTrips.size} registro(s)).",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                        )
                    }
                }

                if (uiState.isGeneratingPdf) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(vertical = 8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = fuelTheme.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Gerando documento PDF...", color = TextPrimary, fontSize = 12.sp)
                    }
                }

                TripPdfModality.entries.forEach { modality ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .opticalLiquidGlassChip(
                                isSelected = false,
                                accentColor = fuelTheme.primary,
                                cornerRadius = 14.dp
                            )
                            .clickable(enabled = !uiState.isGeneratingPdf) { onGeneratePdf(modality) }
                            .padding(12.dp)
                            .testTag("btn_export_pdf_${modality.id.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = modality.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 13.sp
                                    )
                                )
                                Text(
                                    text = modality.description,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 10.5.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = "Gerar ${modality.title}",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Modal de confirmação / ações após geração do PDF (Abrir, Compartilhar, Salvar)
    uiState.generatedPdf?.let { pdf ->
        AutovexDialog(
            onDismissRequest = onDismissGeneratedPdf,
            title = "PDF PRONTO: ${pdf.modality.title.uppercase()}",
            icon = Icons.Filled.PictureAsPdf,
            confirmText = "FECHAR",
            onConfirm = onDismissGeneratedPdf,
            dismissText = null,
            onDismiss = null,
            accentColor = fuelTheme.primary,
            testTag = "dialog_generated_pdf",
            confirmButtonTestTag = "btn_close_generated_pdf"
        ) {
            AutovexInsetField(
                cutCornerSize = 6.dp,
                cornerRadius = 0.dp,
                accentColor = fuelTheme.primary,
                hasAccentSeam = true,
                contentPadding = PaddingValues(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Arquivo: ${pdf.file.name}\nPáginas: ${pdf.pageCount} • Registros incluídos: ${pdf.recordCount}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            color = TextPrimary
                        )
                    )
                    if (pdf.recordCount == 0) {
                        Text(
                            text = "Obs.: nenhum registro correspondia aos filtros; o PDF foi gerado com resumo informativo de período vazio.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = InterFontFamily,
                                color = TextSecondary
                            )
                        )
                    }
                }
            }
            AutovexIndustrialButton(
                text = "ABRIR PDF",
                icon = Icons.Filled.OpenInNew,
                onClick = {
                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(pdf.contentUri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(viewIntent, "Abrir relatório PDF"))
                    }
                },
                type = IndustrialButtonType.ORANGE_PRIMARY,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_open_generated_pdf"
            )
            AutovexIndustrialButton(
                text = "COMPARTILHAR",
                icon = Icons.Filled.Share,
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, pdf.contentUri)
                        putExtra(Intent.EXTRA_SUBJECT, "AUTOVEX 2.0 - ${pdf.modality.title}")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar PDF"))
                    }
                },
                type = IndustrialButtonType.STEEL_SECONDARY,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_share_generated_pdf"
            )
            AutovexIndustrialButton(
                text = "SALVAR NO DISPOSITIVO",
                icon = Icons.Filled.Download,
                onClick = { savePdfLauncher.launch(pdf.file.name) },
                type = IndustrialButtonType.STEEL_SECONDARY,
                modifier = Modifier.fillMaxWidth(),
                testTag = "btn_save_generated_pdf_saf"
            )
        }
    }
}

@Composable
private fun GeneralReportPanel(
    report: GeneralTripReport,
    reconciliation: MileageReconciliationResult? = null
) {
    val hasBaseline = reconciliation?.hasReliableBaseline == true
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        testTag = "panel_report_general"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "RELATÓRIO GERAL DE VIAGENS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile(
                    label = "Deslocamentos Reg.",
                    value = "${report.totalTrips}",
                    subtext = "${report.workTrips} trab. • ${report.personalTrips} pess. reg.",
                    modifier = Modifier
                        .weight(1f)
                        .testTag("report_general_trips")
                )
                if (hasBaseline && reconciliation != null) {
                    val startOdo = reconciliation.baselineStartOdometer ?: 0.0
                    val endOdo = reconciliation.baselineEndOdometer ?: 0.0
                    ReportStatTile(
                        label = "KM Total Reconc.",
                        value = "${Formatters.formatNumber(reconciliation.totalKm, 1)} km",
                        subtext = "Odôm. ${Formatters.formatNumber(startOdo, 0)}–${Formatters.formatNumber(endOdo, 0)} km",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_general_km")
                    )
                } else {
                    ReportStatTile(
                        label = "KM Total (Sem base)",
                        value = "Sem baseline",
                        subtext = "${Formatters.formatNumber(report.totalKm, 1)} km em viag. reg.",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_general_km")
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasBaseline && reconciliation != null) {
                    val splitSubtext = if (reconciliation.explicitPersonalTripsCount > 0) {
                        "${reconciliation.validWorkTripsCount} trab. • ${reconciliation.explicitPersonalTripsCount} pess. reg. (s/ soma)"
                    } else {
                        "${reconciliation.validWorkTripsCount} trab. • pessoal padrão"
                    }
                    ReportStatTile(
                        label = "Trabalho / Pessoal Auto",
                        value = "${Formatters.formatNumber(reconciliation.workKm, 1)} / ${Formatters.formatNumber(reconciliation.personalKm, 1)} km",
                        subtext = splitSubtext,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_general_split")
                    )
                } else {
                    ReportStatTile(
                        label = "Trabalho / Pessoal (Reg.)",
                        value = "${report.workTrips} / ${report.personalTrips}",
                        subtext = "${Formatters.formatNumber(report.workKm, 1)} / ${Formatters.formatNumber(report.personalKm, 1)} km",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("report_general_split")
                    )
                }
                ReportStatTile(
                    label = "Tempo & Veloc.",
                    value = TripAnalyticsEngine.formatDuration(report.totalDurationMinutes),
                    subtext = report.avgRecordedSpeedKmh?.let { "Média ${Formatters.formatNumber(it, 0)} km/h" } ?: "Velocidade: —",
                    modifier = Modifier.weight(1f)
                )
            }
            if (!hasBaseline) {
                Text(
                    text = "Sem baseline confiável de odômetro no período — exibindo apenas deslocamentos explicitamente registrados.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0xFFFFB300),
                        fontSize = 10.sp
                    ),
                    modifier = Modifier.testTag("report_general_no_baseline")
                )
            }
            if (report.topCities.isNotEmpty()) {
                Text("Cidades Mais Atendidas", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                report.topCities.forEach { city ->
                    TripDetailLine("${city.label} (${city.count}x)", "${Formatters.formatNumber(city.value, 1)} km")
                }
            }
            if (report.topRoutes.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("Trajetos Frequentes", style = MaterialTheme.typography.labelSmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold))
                report.topRoutes.forEach { route ->
                    TripDetailLine(route.label, "${Formatters.formatNumber(route.value, 1)} km • ${route.count}x")
                }
            }
        }
    }
}

@Composable
private fun DetailedHistoryReportPanel(
    rows: List<DetailedTripReportRow>,
    enrichedTrips: List<TripEnrichedItem>,
    onOpenTripDetail: (TripEnrichedItem) -> Unit
) {
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        testTag = "panel_report_detailed"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "HISTÓRICO DETALHADO (${rows.size} REGISTRO(S))",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            if (rows.isEmpty()) {
                Text(
                    text = "Nenhum deslocamento encontrado para os filtros selecionados.",
                    style = MaterialTheme.typography.bodySmall.copy(color = TextSecondary)
                )
            } else {
                rows.forEachIndexed { idx, row ->
                    val item = enrichedTrips.getOrNull(idx)
                    AutovexInsetField(
                        cutCornerSize = 0.dp,
                        cornerRadius = 8.dp,
                        contentPadding = PaddingValues(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = item != null) { item?.let(onOpenTripDetail) }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${row.dateStartText} • ${row.timeStartText}–${row.timeEndText} (${row.durationText})",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = OrbitronFontFamily,
                                        fontFeatureSettings = "tnum",
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = row.purposeLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        fontSize = 9.5.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "${row.origin} ➔ ${row.destination}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Distância: ${Formatters.formatNumber(row.distanceKm, 1)} km • Pedágios: ${row.tollsCount} (${Formatters.formatCurrency(row.tollsAmount)}) • Prev.: ${Formatters.formatCurrency(row.expectedReimbursement)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                            )
                            val trip = item?.trip
                            val gpsDescription = trip?.let { savedTrip ->
                                when (savedTrip.distanceSource) {
                                    "GPS" -> "GPS mediu ${Formatters.formatNumber(savedTrip.gpsDistanceKm ?: 0.0, 1)} km"
                                    "GPS_PLUS_ODOMETER_RECOVERY" -> "GPS ${Formatters.formatNumber(savedTrip.gpsDistanceKm ?: 0.0, 1)} km + odômetro recuperou ${Formatters.formatNumber(savedTrip.odometerRecoveredDistanceKm ?: 0.0, 1)} km"
                                    "ODOMETER_ONLY" -> "Distância calculada pelo odômetro: ${Formatters.formatNumber(savedTrip.odometerRecoveredDistanceKm ?: row.distanceKm, 1)} km"
                                    else -> "Telemetria GPS não registrada neste histórico"
                                }
                            } ?: "Telemetria GPS não registrada neste histórico"
                            Text(
                                text = gpsDescription,
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
                            )
                            trip?.let { savedTrip ->
                                if (savedTrip.gpsMaxSpeedKmh != null || savedTrip.gpsMovingTimeMs != null || savedTrip.gpsStoppedTimeMs != null) {
                                    val maxSpeed = savedTrip.gpsMaxSpeedKmh?.let { " • Máx. GPS: ${Formatters.formatNumber(it, 1)} km/h" }.orEmpty()
                                    val moving = savedTrip.gpsMovingTimeMs?.let { " • Em movimento: ${TripAnalyticsEngine.formatDuration(it / 60_000L)}" }.orEmpty()
                                    val stopped = savedTrip.gpsStoppedTimeMs?.let { " • Parado: ${TripAnalyticsEngine.formatDuration(it / 60_000L)}" }.orEmpty()
                                    Text(
                                        text = (maxSpeed + moving + stopped).removePrefix(" • "),
                                        style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp)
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
private fun ProfessionalFinanceReportPanel(
    report: ProfessionalFinanceReport,
    onOpenTripDetail: (TripEnrichedItem) -> Unit
) {
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        testTag = "panel_report_financial"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "RELATÓRIO FINANCEIRO PROFISSIONAL",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = RajdhaniFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Previsto KM", Formatters.formatCurrency(report.expectedKmTotal), "${Formatters.formatNumber(report.totalWorkKm, 1)} km (${report.workTripsCount} viag.)", Modifier.weight(1f))
                ReportStatTile("Previsto Pedágios", Formatters.formatCurrency(report.expectedTollsTotal), "Passagens vinculadas", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Consolidado", Formatters.formatCurrency(report.totalExpected), "Recuperado ${Formatters.formatNumber(report.recoveryPercent, 1)}%", Modifier.weight(1f), accent = LocalFuelVisualTheme.current.primary)
                ReportStatTile("Recebido / Pend.", Formatters.formatCurrency(report.totalReceived), "Saldo pend.: ${Formatters.formatCurrency(report.totalPending)}", Modifier.weight(1f), accent = Color(0xFF4CAF50))
            }

            if (report.rateBreakdown.isNotEmpty()) {
                Text("Tarifas Históricas Aplicadas", style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontWeight = FontWeight.Bold))
                report.rateBreakdown.forEach { tier ->
                    TripDetailLine(
                        "${Formatters.formatCurrency(tier.ratePerKm)}/km (${tier.tripsCount} viag.)",
                        "${Formatters.formatNumber(tier.totalKm, 1)} km • ${Formatters.formatCurrency(tier.expectedAmount)}"
                    )
                }
            }

            report.items.forEach { item ->
                AutovexInsetField(
                    cutCornerSize = 0.dp,
                    cornerRadius = 8.dp,
                    contentPadding = PaddingValues(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenTripDetail(item) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.originCity} ➔ ${item.destinationCity}",
                                style = MaterialTheme.typography.bodySmall.copy(color = TextPrimary, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatShortDate(item.trip.startTimestamp)} • ${Formatters.formatNumber(item.distanceKm, 1)} km @ ${Formatters.formatCurrency(item.trip.ratePerKm)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 10.sp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatCurrency(item.totalExpectedReimbursement),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = OrbitronFontFamily, fontFeatureSettings = "tnum", fontWeight = FontWeight.Bold, color = TextPrimary),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Pend: ${Formatters.formatCurrency(item.pendingAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = TextSecondary),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStatTile(
    label: String,
    value: String,
    subtext: String,
    modifier: Modifier = Modifier,
    accent: Color = TextPrimary
) {
    val valueFontSize = when {
        value.length >= 17 -> 9.5.sp
        value.length >= 14 -> 10.5.sp
        value.length >= 11 -> 12.sp
        else -> 13.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 8.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = accent != TextPrimary,
        contentPadding = PaddingValues(10.dp),
        modifier = modifier.semantics(mergeDescendants = true) {}
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = TextSecondary, fontSize = 9.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = OxaniumFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(color = TextMuted, fontSize = 9.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ReconciledMileagePanel(
    reconciliation: MileageReconciliationResult?,
    panelTag: String,
    modifier: Modifier = Modifier,
    periodLabel: String? = null
) {
    val fuelTheme = LocalFuelVisualTheme.current
    val visibleAnomalies = reconciliation?.anomalies
        ?.filter { it.type != MileageAnomalyType.NO_RELIABLE_BASELINE }
        .orEmpty()

    AutovexMetallicPanel(
        modifier = modifier.fillMaxWidth(),
        testTag = panelTag
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Route,
                    contentDescription = null,
                    tint = fuelTheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "RECONCILIAÇÃO AUTOMÁTICA DE KM",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = RajdhaniFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = TextPrimary
                        )
                    )
                    Text(
                        text = buildString {
                            append("Pessoal por padrão • Trabalho por deslocamento validado")
                            if (!periodLabel.isNullOrBlank()) {
                                append(" • Filtro: ")
                                append(periodLabel)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TextSecondary,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            if (reconciliation == null || !reconciliation.hasReliableBaseline) {
                val warnColor = Color(0xFFFFB300)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = warnColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, warnColor.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${panelTag}_no_baseline")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Baseline insuficiente",
                            tint = warnColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Baseline de odômetro insuficiente",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = TextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "São necessários ao menos dois marcos válidos e crescentes de odômetro (inicial, abastecimento ou leitura atual) para calcular trabalho e uso pessoal definitivos.",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = TextSecondary,
                                    fontSize = 10.5.sp
                                )
                            )
                        }
                    }
                }
            } else {
                val startOdo = reconciliation.baselineStartOdometer ?: 0.0
                val endOdo = reconciliation.baselineEndOdometer ?: 0.0
                ReportStatTile(
                    label = "KM Total Reconciliado",
                    value = "${Formatters.formatNumber(reconciliation.totalKm, 1)} km",
                    subtext = "Odômetro ${Formatters.formatNumber(startOdo, 0)}–${Formatters.formatNumber(endOdo, 0)} km",
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${panelTag}_total_km")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportStatTile(
                        label = "KM de Trabalho",
                        value = "${Formatters.formatNumber(reconciliation.workKm, 1)} km",
                        subtext = "${reconciliation.validWorkTripsCount} desloc. válido(s) (${Formatters.formatNumber(reconciliation.workPercentage, 0)}%)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${panelTag}_work_km"),
                        accent = fuelTheme.primary
                    )
                    ReportStatTile(
                        label = "KM Pessoal (Auto)",
                        value = "${Formatters.formatNumber(reconciliation.personalKm, 1)} km",
                        subtext = "Padrão + residual (${Formatters.formatNumber(reconciliation.personalPercentage, 0)}%)",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("${panelTag}_personal_km"),
                        accent = Color(0xFF81D4FA)
                    )
                }

                if (reconciliation.explicitPersonalTripsCount > 0 || reconciliation.inProgressTripsCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.04f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${panelTag}_complementary_info")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            if (reconciliation.explicitPersonalTripsCount > 0) {
                                Text(
                                    text = "Info complementar: ${reconciliation.explicitPersonalTripsCount} desloc. pessoal(is) explícito(s) (${Formatters.formatNumber(reconciliation.explicitPersonalTripsKm, 1)} km) — já contemplado no KM Pessoal, sem soma duplicada.",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextSecondary,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                            if (reconciliation.inProgressTripsCount > 0) {
                                Text(
                                    text = "${reconciliation.inProgressTripsCount} deslocamento(s) em andamento não entra(m) no cálculo até a finalização.",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextMuted,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (visibleAnomalies.isNotEmpty()) {
                Text(
                    text = "ALERTAS DE RECONCILIAÇÃO (${visibleAnomalies.size})",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = RajdhaniFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFB300),
                        fontSize = 10.sp
                    ),
                    modifier = Modifier.testTag("${panelTag}_anomalies_header")
                )
                visibleAnomalies.forEachIndexed { idx, anomaly ->
                    val accentColor = when (anomaly.severity) {
                        MileageAnomalySeverity.ERROR -> Color(0xFFFF5252)
                        MileageAnomalySeverity.WARNING -> Color(0xFFFFB300)
                        MileageAnomalySeverity.INFO -> Color(0xFF64B5F6)
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${panelTag}_anomaly_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = anomaly.title,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = anomaly.title,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TextPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    )
                                )
                                Text(
                                    text = anomaly.description,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = TextSecondary,
                                        fontSize = 10.sp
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

