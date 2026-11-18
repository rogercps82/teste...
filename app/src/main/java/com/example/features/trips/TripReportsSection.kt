package com.example.features.trips

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfModality
import com.example.core.util.Formatters
import com.example.domain.model.DetailedTripReportRow
import com.example.domain.model.GeneralTripReport
import com.example.domain.model.ProfessionalFinanceReport
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripEnrichedItem
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.IndustrialButtonType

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
                Surface(
                    shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                    color = if (selected) Color(0xFFFF7A00) else Color(0xFF151B24),
                    border = BorderStroke(1.dp, if (selected) Color(0xFFFF9900) else Color(0xFF2B3848)),
                    modifier = Modifier
                        .clickable { onSelectReportCategory(category) }
                        .testTag("btn_report_cat_${category.name.lowercase()}")
                ) {
                    Text(
                        text = category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (selected) Color.Black else Color(0xFFC2CFDE)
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
                    GeneralReportPanel(report = report)
                }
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
                        tint = Color(0xFFFF7A00),
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "EXPORTAÇÃO DE PDFs (100% OFFLINE)",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Black,
                                fontSize = 11.5.sp,
                                color = Color(0xFFFF9900)
                            )
                        )
                        Text(
                            text = "Gere documentos formatados com os filtros atuais (${uiState.filteredTrips.size} registro(s)).",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color(0xFF9EB0C4),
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
                            color = Color(0xFFFF7A00),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text("Gerando documento PDF...", color = Color(0xFFF1F5FA), fontSize = 12.sp)
                    }
                }

                TripPdfModality.entries.forEach { modality ->
                    Surface(
                        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                        color = Color(0xFF10151E),
                        border = BorderStroke(1.dp, Color(0xFF283648)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !uiState.isGeneratingPdf) { onGeneratePdf(modality) }
                            .testTag("btn_export_pdf_${modality.id.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = modality.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFF1F5FA),
                                        fontSize = 13.sp
                                    )
                                )
                                Text(
                                    text = modality.description,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFF8FA2B8),
                                        fontSize = 10.5.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.Description,
                                contentDescription = "Gerar ${modality.title}",
                                tint = Color(0xFF00E5FF),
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
        AlertDialog(
            onDismissRequest = onDismissGeneratedPdf,
            containerColor = Color(0xFF141922),
            title = {
                Text(
                    text = "PDF PRONTO: ${pdf.modality.title.uppercase()}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF00E5FF)
                    )
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Arquivo: ${pdf.file.name}\nPáginas: ${pdf.pageCount} • Registros incluídos: ${pdf.recordCount}",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFDCE6F2))
                    )
                    if (pdf.recordCount == 0) {
                        Text(
                            text = "Obs.: nenhum registro correspondia aos filtros; o PDF foi gerado com resumo informativo de período vazio.",
                            style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFFB300))
                        )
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
            },
            confirmButton = {
                TextButton(onClick = onDismissGeneratedPdf) {
                    Text("FECHAR", color = Color(0xFF9EADBD))
                }
            }
        )
    }
}

@Composable
private fun GeneralReportPanel(report: GeneralTripReport) {
    AutovexMetallicPanel(
        modifier = Modifier.fillMaxWidth(),
        testTag = "panel_report_general"
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "RELATÓRIO GERAL DE VIAGENS",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFF9900)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Deslocamentos", "${report.totalTrips}", "${report.completedTrips} concl. • ${report.activeTrips} ativo(s)", Modifier.weight(1f))
                ReportStatTile("Quilometragem", "${Formatters.formatNumber(report.totalKm, 1)} km", "Média ${Formatters.formatNumber(report.avgDistanceKm, 1)} km/viagem", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Trabalho / Pessoal", "${report.workTrips} / ${report.personalTrips}", "${Formatters.formatNumber(report.workKm, 0)} / ${Formatters.formatNumber(report.personalKm, 0)} km", Modifier.weight(1f))
                ReportStatTile(
                    label = "Tempo & Veloc.",
                    value = TripAnalyticsEngine.formatDuration(report.totalDurationMinutes),
                    subtext = report.avgRecordedSpeedKmh?.let { "Média ${Formatters.formatNumber(it, 0)} km/h" } ?: "Velocidade: —",
                    modifier = Modifier.weight(1f)
                )
            }
            if (report.topCities.isNotEmpty()) {
                Text("Cidades Mais Atendidas", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF00E5FF), fontWeight = FontWeight.Bold))
                report.topCities.forEach { city ->
                    TripDetailLine("${city.label} (${city.count}x)", "${Formatters.formatNumber(city.value, 1)} km")
                }
            }
            if (report.topRoutes.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text("Trajetos Frequentes", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFFFF9900), fontWeight = FontWeight.Bold))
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
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF00E5FF)
                )
            )
            if (rows.isEmpty()) {
                Text(
                    text = "Nenhum deslocamento encontrado para os filtros selecionados.",
                    style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFF8FA2B8))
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
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFF00E5FF),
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
                                        color = if (row.purposeLabel == "Trabalho") Color(0xFFFF7A00) else Color(0xFF4CAF50),
                                        fontSize = 9.5.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = "${row.origin} ➔ ${row.destination}",
                                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Distância: ${Formatters.formatNumber(row.distanceKm, 1)} km • Pedágios: ${row.tollsCount} (${Formatters.formatCurrency(row.tollsAmount)}) • Prev.: ${Formatters.formatCurrency(row.expectedReimbursement)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9EB0C4), fontSize = 10.sp)
                            )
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
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFFFF9900)
                )
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Previsto KM", Formatters.formatCurrency(report.expectedKmTotal), "${Formatters.formatNumber(report.totalWorkKm, 1)} km (${report.workTripsCount} viag.)", Modifier.weight(1f))
                ReportStatTile("Previsto Pedágios", Formatters.formatCurrency(report.expectedTollsTotal), "Passagens vinculadas", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportStatTile("Consolidado", Formatters.formatCurrency(report.totalExpected), "Recuperado ${Formatters.formatNumber(report.recoveryPercent, 1)}%", Modifier.weight(1f), accent = Color(0xFF00E5FF))
                ReportStatTile("Recebido / Pend.", Formatters.formatCurrency(report.totalReceived), "Saldo pend.: ${Formatters.formatCurrency(report.totalPending)}", Modifier.weight(1f), accent = Color(0xFF4CAF50))
            }

            if (report.rateBreakdown.isNotEmpty()) {
                Text("Tarifas Históricas Aplicadas", style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9EB0C4), fontWeight = FontWeight.Bold))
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
                                style = MaterialTheme.typography.bodySmall.copy(color = Color(0xFFF1F5FA), fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatShortDate(item.trip.startTimestamp)} • ${Formatters.formatNumber(item.distanceKm, 1)} km @ ${Formatters.formatCurrency(item.trip.ratePerKm)}",
                                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 10.sp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.formatCurrency(item.totalExpectedReimbursement),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = Color(0xFF00E5FF)),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Pend: ${Formatters.formatCurrency(item.pendingAmount)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, color = if (item.pendingAmount <= 0.01) Color(0xFF4CAF50) else Color(0xFFFFB300)),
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
    accent: Color = Color(0xFFF1F5FA)
) {
    val valueFontSize = when {
        value.length >= 14 -> 11.sp
        value.length >= 11 -> 12.sp
        else -> 13.5.sp
    }
    AutovexInsetField(
        cutCornerSize = 8.dp,
        cornerRadius = 0.dp,
        accentColor = accent,
        hasAccentSeam = accent != Color(0xFFF1F5FA),
        contentPadding = PaddingValues(10.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF8FA2B8), fontSize = 9.5.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Black,
                    color = accent,
                    fontSize = valueFontSize
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF6B7A8D), fontSize = 9.sp),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
