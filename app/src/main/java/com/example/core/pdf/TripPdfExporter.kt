package com.example.core.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.core.util.Formatters
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFilterState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class TripPdfModality(val id: String, val title: String, val filePrefix: String, val description: String) {
    PERSONAL_TRIPS(
        id = "PERSONAL_TRIPS",
        title = "Deslocamentos Pessoais",
        filePrefix = "autovex_deslocamentos_pessoais",
        description = "Lista exclusiva de trechos particulares, horários, odômetros e distâncias."
    ),
    WORK_TRIPS(
        id = "WORK_TRIPS",
        title = "Deslocamentos Profissionais",
        filePrefix = "autovex_deslocamentos_profissionais",
        description = "Trechos a trabalho com tarifa histórica aplicada, pedágios e valores previstos."
    ),
    ALL_TRIPS(
        id = "ALL_TRIPS",
        title = "Todos os Deslocamentos",
        filePrefix = "autovex_todos_deslocamentos",
        description = "Visão consolidada de deslocamentos profissionais e pessoais com totais."
    ),
    FINANCIAL_REPORT(
        id = "FINANCIAL_REPORT",
        title = "Relatório Financeiro",
        filePrefix = "autovex_relatorio_financeiro_viagens",
        description = "Análise de KM reembolsável, pedágios, recebido, saldo pendente e recuperação."
    ),
    DETAILED_HISTORY(
        id = "DETAILED_HISTORY",
        title = "Histórico Detalhado",
        filePrefix = "autovex_historico_detalhado_viagens",
        description = "Registro completo linha a linha com horários inicial/final, duração e observações."
    ),
    EXPENSE_ACCOUNTABILITY(
        id = "EXPENSE_ACCOUNTABILITY",
        title = "Prestação de Contas",
        filePrefix = "autovex_prestacao_contas",
        description = "Documento formal para conferência corporativa com KM, pedágios vinculados e totais."
    )
}

data class GeneratedTripPdf(
    val modality: TripPdfModality,
    val file: File,
    val contentUri: Uri,
    val pageCount: Int,
    val recordCount: Int
)

class TripPdfExporter(private val context: Context) {

    companion object {
        private const val PAGE_WIDTH = 595
        private const val PAGE_HEIGHT = 842
        private const val MARGIN_H = 32f
        private const val MARGIN_TOP = 34f
        private const val FOOTER_Y = 816f
        private const val CONTENT_BOTTOM = 785f
    }

    private val reportsDir: File
        get() = File(context.filesDir, "autovex_trip_reports").apply {
            if (!exists()) mkdirs()
        }

    suspend fun generatePdfFile(
        modality: TripPdfModality,
        items: List<TripEnrichedItem>,
        filterState: TripFilterState,
        vehicleLabel: String
    ): Result<GeneratedTripPdf> = withContext(Dispatchers.IO) {
        try {
            val scopedItems = scopeItemsForModality(modality, items)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val targetFile = File(reportsDir, "${modality.filePrefix}_$stamp.pdf")

            val pageCount = FileOutputStream(targetFile).use { fos ->
                writePdfToStream(
                    outputStream = fos,
                    modality = modality,
                    scopedItems = scopedItems,
                    filterState = filterState,
                    vehicleLabel = vehicleLabel
                )
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )

            Result.success(
                GeneratedTripPdf(
                    modality = modality,
                    file = targetFile,
                    contentUri = uri,
                    pageCount = pageCount,
                    recordCount = scopedItems.size
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun copyPdfFileToUri(sourceFile: File, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!sourceFile.exists() || sourceFile.length() == 0L) {
                return@withContext Result.failure(IllegalStateException("Arquivo PDF temporário não encontrado."))
            }
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: return@withContext Result.failure(IllegalStateException("Não foi possível abrir o local selecionado para salvar o PDF."))
            out.use { output ->
                sourceFile.inputStream().use { input ->
                    input.copyTo(output)
                }
                output.flush()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun scopeItemsForModality(
        modality: TripPdfModality,
        items: List<TripEnrichedItem>
    ): List<TripEnrichedItem> {
        return when (modality) {
            TripPdfModality.PERSONAL_TRIPS -> items.filter { it.trip.purpose == "PESSOAL" }
            TripPdfModality.WORK_TRIPS,
            TripPdfModality.FINANCIAL_REPORT,
            TripPdfModality.EXPENSE_ACCOUNTABILITY -> items.filter { it.trip.purpose == "TRABALHO" }
            TripPdfModality.ALL_TRIPS,
            TripPdfModality.DETAILED_HISTORY -> items
        }
    }

    private fun writePdfToStream(
        outputStream: OutputStream,
        modality: TripPdfModality,
        scopedItems: List<TripEnrichedItem>,
        filterState: TripFilterState,
        vehicleLabel: String
    ): Int {
        val doc = PdfDocument()
        val generatedAt = System.currentTimeMillis()
        val filterSummary = buildFilterSummary(filterState)

        val pages = mutableListOf<PdfDocument.Page>()
        var pageIndex = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
        var canvas = currentPage.canvas
        var y = drawDocumentHeader(canvas, modality, vehicleLabel, filterSummary, generatedAt, isContinuation = false)

        fun startNewPage(drawTableHeader: (() -> Unit)? = null) {
            pages.add(currentPage)
            pageIndex++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create())
            canvas = currentPage.canvas
            y = drawDocumentHeader(canvas, modality, vehicleLabel, filterSummary, generatedAt, isContinuation = true)
            drawTableHeader?.invoke()
        }

        // Resumo executivo (KPIs) na primeira página
        y = drawExecutiveKpis(canvas, modality, scopedItems, y)
        y += 10f

        if (scopedItems.isEmpty()) {
            val emptyBoxPaint = Paint().apply {
                color = Color.parseColor("#F5F7FA")
                style = Paint.Style.FILL
            }
            val borderPaint = Paint().apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 64f, emptyBoxPaint)
            canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 64f, borderPaint)

            val emptyPaint = Paint().apply {
                color = Color.parseColor("#334155")
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            canvas.drawText("Nenhum deslocamento encontrado para este filtro/modalidade.", MARGIN_H + 14f, y + 28f, emptyPaint)
            val hintPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 9.5f
                isAntiAlias = true
            }
            canvas.drawText("Ajuste os filtros aplicados ou registre novos deslocamentos no Módulo Viagens.", MARGIN_H + 14f, y + 46f, hintPaint)
        } else {
            val isFinancial = modality == TripPdfModality.FINANCIAL_REPORT || modality == TripPdfModality.EXPENSE_ACCOUNTABILITY
            val rows = TripAnalyticsEngine.buildDetailedRows(scopedItems)

            fun drawTableColumnsHeader() {
                val hdrBg = Paint().apply {
                    color = Color.parseColor("#111827")
                    style = Paint.Style.FILL
                }
                canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + 22f, hdrBg)
                val colPaint = Paint().apply {
                    color = Color.WHITE
                    textSize = 8f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    isAntiAlias = true
                }
                if (isFinancial) {
                    canvas.drawText("DATA", MARGIN_H + 6f, y + 14f, colPaint)
                    canvas.drawText("TRAJETO", MARGIN_H + 62f, y + 14f, colPaint)
                    canvas.drawText("KM", MARGIN_H + 224f, y + 14f, colPaint)
                    canvas.drawText("TARIFA", MARGIN_H + 266f, y + 14f, colPaint)
                    canvas.drawText("PEDÁGIO", MARGIN_H + 318f, y + 14f, colPaint)
                    canvas.drawText("PREVISTO", MARGIN_H + 374f, y + 14f, colPaint)
                    canvas.drawText("RECEB.", MARGIN_H + 432f, y + 14f, colPaint)
                    canvas.drawText("STATUS", MARGIN_H + 482f, y + 14f, colPaint)
                } else {
                    canvas.drawText("DATA", MARGIN_H + 6f, y + 14f, colPaint)
                    canvas.drawText("HORA", MARGIN_H + 62f, y + 14f, colPaint)
                    canvas.drawText("ORIGEM ➔ DESTINO", MARGIN_H + 122f, y + 14f, colPaint)
                    canvas.drawText("TIPO", MARGIN_H + 312f, y + 14f, colPaint)
                    canvas.drawText("KM", MARGIN_H + 362f, y + 14f, colPaint)
                    canvas.drawText("PEDÁGIO", MARGIN_H + 408f, y + 14f, colPaint)
                    canvas.drawText("VALOR/DUR.", MARGIN_H + 462f, y + 14f, colPaint)
                }
                y += 24f
            }

            drawTableColumnsHeader()

            val cellPaint = Paint().apply {
                color = Color.parseColor("#1E293B")
                textSize = 8f
                isAntiAlias = true
            }
            val subCellPaint = Paint().apply {
                color = Color.parseColor("#64748B")
                textSize = 7f
                isAntiAlias = true
            }
            val stripePaint = Paint().apply {
                color = Color.parseColor("#F8FAFC")
                style = Paint.Style.FILL
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E2E8F0")
                strokeWidth = 0.7f
            }

            rows.forEachIndexed { idx, row ->
                val hasExtraLine = modality == TripPdfModality.DETAILED_HISTORY || row.notes.isNotBlank() || isFinancial
                val rowHeight = if (hasExtraLine) 28f else 20f
                if (y + rowHeight > CONTENT_BOTTOM) {
                    startNewPage { drawTableColumnsHeader() }
                }

                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, PAGE_WIDTH - MARGIN_H, y + rowHeight, stripePaint)
                }

                if (isFinancial) {
                    val route = truncateText("${row.origin} -> ${row.destination}", 30)
                    canvas.drawText(row.dateStartText, MARGIN_H + 6f, y + 12f, cellPaint)
                    canvas.drawText(route, MARGIN_H + 62f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatNumber(row.distanceKm, 1), MARGIN_H + 224f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatCurrency(row.ratePerKm), MARGIN_H + 266f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatCurrency(row.tollsAmount), MARGIN_H + 318f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatCurrency(row.expectedReimbursement), MARGIN_H + 374f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatCurrency(row.receivedAmount), MARGIN_H + 432f, y + 12f, cellPaint)
                    canvas.drawText(truncateText(row.statusLabel, 9), MARGIN_H + 482f, y + 12f, cellPaint)

                    val subLine = "Início ${row.timeStartText} • Fim ${row.timeEndText} (${row.durationText}) • Pendente: ${Formatters.formatCurrency(row.pendingAmount)}"
                    canvas.drawText(truncateText(subLine, 85), MARGIN_H + 62f, y + 23f, subCellPaint)
                } else {
                    val route = truncateText("${row.origin} -> ${row.destination}", 36)
                    val timeSlot = "${row.timeStartText}-${row.timeEndText}"
                    val valueOrDur = if (row.purposeLabel == "Trabalho") {
                        Formatters.formatCurrency(row.expectedReimbursement)
                    } else {
                        row.durationText
                    }
                    canvas.drawText(row.dateStartText, MARGIN_H + 6f, y + 12f, cellPaint)
                    canvas.drawText(timeSlot, MARGIN_H + 62f, y + 12f, cellPaint)
                    canvas.drawText(route, MARGIN_H + 122f, y + 12f, cellPaint)
                    canvas.drawText(row.purposeLabel, MARGIN_H + 312f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatNumber(row.distanceKm, 1), MARGIN_H + 362f, y + 12f, cellPaint)
                    canvas.drawText(Formatters.formatCurrency(row.tollsAmount), MARGIN_H + 408f, y + 12f, cellPaint)
                    canvas.drawText(truncateText(valueOrDur, 14), MARGIN_H + 462f, y + 12f, cellPaint)

                    if (hasExtraLine) {
                        val odoStr = "Odôm: ${Formatters.formatNumber(row.startOdometer, 0)} -> ${row.endOdometer?.let { Formatters.formatNumber(it, 0) } ?: "—"} km • Duração: ${row.durationText}" +
                            if (row.notes.isNotBlank()) " • Obs: ${row.notes}" else ""
                        canvas.drawText(truncateText(odoStr, 86), MARGIN_H + 122f, y + 23f, subCellPaint)
                    }
                }

                canvas.drawLine(MARGIN_H, y + rowHeight, PAGE_WIDTH - MARGIN_H, y + rowHeight, linePaint)
                y += rowHeight
            }

            // Seção de Totais Consolidados ao final da tabela
            if (y + 52f > CONTENT_BOTTOM) {
                startNewPage(null)
            }
            y += 10f
            drawTotalsBox(canvas, modality, scopedItems, y)
        }

        pages.add(currentPage)

        // Atualiza rodapé com "Página X de Y" em todas as páginas antes de finalizar cada página
        val totalPages = pages.size
        pages.forEachIndexed { index, page ->
            drawPageFooter(page.canvas, index + 1, totalPages, generatedAt)
            doc.finishPage(page)
        }

        doc.writeTo(outputStream)
        outputStream.flush()
        doc.close()
        return totalPages
    }

    private fun drawDocumentHeader(
        canvas: Canvas,
        modality: TripPdfModality,
        vehicleLabel: String,
        filterSummary: String,
        generatedAt: Long,
        isContinuation: Boolean
    ): Float {
        val bannerPaint = Paint().apply {
            color = Color.parseColor("#0B0E14")
            style = Paint.Style.FILL
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#FF7A00")
            style = Paint.Style.FILL
        }
        val bannerHeight = if (isContinuation) 54f else 76f
        canvas.drawRect(MARGIN_H, MARGIN_TOP, PAGE_WIDTH - MARGIN_H, MARGIN_TOP + bannerHeight, bannerPaint)
        canvas.drawRect(MARGIN_H, MARGIN_TOP + bannerHeight - 3f, PAGE_WIDTH - MARGIN_H, MARGIN_TOP + bannerHeight, accentPaint)

        val brandPaint = Paint().apply {
            color = Color.parseColor("#FF8800")
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = if (isContinuation) 12f else 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            textSize = 8.5f
            isAntiAlias = true
        }

        canvas.drawText("AUTOVEX 2.0 • RELATÓRIO OFFLINE", MARGIN_H + 12f, MARGIN_TOP + 17f, brandPaint)
        val headerTitle = if (isContinuation) "${modality.title} (Continuação)" else modality.title
        canvas.drawText(headerTitle, MARGIN_H + 12f, MARGIN_TOP + 36f, titlePaint)

        val rightDate = "Emitido em ${Formatters.formatDate(generatedAt)}"
        val rightWidth = metaPaint.measureText(rightDate)
        canvas.drawText(rightDate, PAGE_WIDTH - MARGIN_H - 12f - rightWidth, MARGIN_TOP + 17f, metaPaint)

        if (!isContinuation) {
            canvas.drawText("Veículo: ${truncateText(vehicleLabel, 38)}  |  $filterSummary", MARGIN_H + 12f, MARGIN_TOP + 58f, metaPaint)
        }

        return MARGIN_TOP + bannerHeight + 12f
    }

    private fun drawExecutiveKpis(
        canvas: Canvas,
        modality: TripPdfModality,
        items: List<TripEnrichedItem>,
        startY: Float
    ): Float {
        val completed = items.filter { it.isCompleted }
        val totalKm = completed.sumOf { it.distanceKm }
        val totalTolls = items.sumOf { it.allTollsTotal }
        val totalExpected = items.sumOf { it.totalExpectedReimbursement }
        val totalReceived = items.sumOf { it.receivedAmount }
        val totalPending = items.sumOf { it.pendingAmount }

        val boxPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val lblPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val valPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }

        val kpis: List<Pair<String, String>> = when (modality) {
            TripPdfModality.FINANCIAL_REPORT,
            TripPdfModality.EXPENSE_ACCOUNTABILITY -> listOf(
                "DESLOCAMENTOS" to "${items.size} (${Formatters.formatNumber(totalKm, 1)} km)",
                "PREVISTO TOTAL" to Formatters.formatCurrency(totalExpected),
                "RECEBIDO" to Formatters.formatCurrency(totalReceived),
                "PENDENTE" to Formatters.formatCurrency(totalPending)
            )
            TripPdfModality.PERSONAL_TRIPS -> listOf(
                "DESLOC. PESSOAIS" to "${items.size}",
                "KM RODADO" to "${Formatters.formatNumber(totalKm, 1)} km",
                "PEDÁGIOS" to Formatters.formatCurrency(totalTolls),
                "CONCLUÍDOS" to "${completed.size}"
            )
            else -> listOf(
                "DESLOCAMENTOS" to "${items.size} (${completed.size} concl.)",
                "KM TOTAL" to "${Formatters.formatNumber(totalKm, 1)} km",
                "PEDÁGIOS" to Formatters.formatCurrency(totalTolls),
                "REEMB. PREVISTO" to Formatters.formatCurrency(totalExpected)
            )
        }

        val availWidth = (PAGE_WIDTH - 2 * MARGIN_H)
        val gap = 8f
        val cardWidth = (availWidth - gap * (kpis.size - 1)) / kpis.size
        val cardHeight = 42f

        kpis.forEachIndexed { idx, (label, value) ->
            val left = MARGIN_H + idx * (cardWidth + gap)
            canvas.drawRect(left, startY, left + cardWidth, startY + cardHeight, boxPaint)
            canvas.drawRect(left, startY, left + cardWidth, startY + cardHeight, borderPaint)
            canvas.drawText(label, left + 8f, startY + 15f, lblPaint)
            canvas.drawText(truncateText(value, 18), left + 8f, startY + 32f, valPaint)
        }

        return startY + cardHeight
    }

    private fun drawTotalsBox(
        canvas: Canvas,
        modality: TripPdfModality,
        items: List<TripEnrichedItem>,
        startY: Float
    ) {
        val completed = items.filter { it.isCompleted }
        val totalKm = completed.sumOf { it.distanceKm }
        val kmReimb = items.sumOf { it.kmExpectedReimbursement }
        val tollReimb = items.sumOf { it.tollExpectedReimbursement }
        val allTolls = items.sumOf { it.allTollsTotal }
        val received = items.sumOf { it.receivedAmount }
        val pending = items.sumOf { it.pendingAmount }

        val bg = Paint().apply {
            color = Color.parseColor("#0F172A")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.parseColor("#FF8800")
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }
        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 8.5f
            isAntiAlias = true
        }

        canvas.drawRect(MARGIN_H, startY, PAGE_WIDTH - MARGIN_H, startY + 46f, bg)
        canvas.drawText("TOTAIS CONSOLIDADOS • ${modality.title.uppercase(localeBr)}", MARGIN_H + 10f, startY + 16f, titlePaint)
        val line2 = if (modality == TripPdfModality.PERSONAL_TRIPS) {
            "Registros: ${items.size}   |   Quilometragem Total: ${Formatters.formatNumber(totalKm, 1)} km   |   Pedágios: ${Formatters.formatCurrency(allTolls)}"
        } else {
            "KM: ${Formatters.formatNumber(totalKm, 1)} km (${Formatters.formatCurrency(kmReimb)})  |  Pedágios: ${Formatters.formatCurrency(tollReimb)}  |  Recebido: ${Formatters.formatCurrency(received)}  |  Pendente: ${Formatters.formatCurrency(pending)}"
        }
        canvas.drawText(truncateText(line2, 95), MARGIN_H + 10f, startY + 33f, textPaint)
    }

    private fun drawPageFooter(canvas: Canvas, pageNum: Int, totalPages: Int, generatedAt: Long) {
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        canvas.drawLine(MARGIN_H, FOOTER_Y - 14f, PAGE_WIDTH - MARGIN_H, FOOTER_Y - 14f, linePaint)

        val footerPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 8f
            isAntiAlias = true
        }
        canvas.drawText("AUTOVEX 2.0 • Documento gerado offline em ${Formatters.formatDate(generatedAt)}", MARGIN_H, FOOTER_Y, footerPaint)
        val pageStr = "Página $pageNum de $totalPages"
        val w = footerPaint.measureText(pageStr)
        canvas.drawText(pageStr, PAGE_WIDTH - MARGIN_H - w, FOOTER_Y, footerPaint)
    }

    private fun buildFilterSummary(filterState: TripFilterState): String {
        val parts = buildList {
            add("Período: ${filterState.period.label}")
            if (filterState.purpose.name != "ALL") add("Finalidade: ${filterState.purpose.label}")
            if (filterState.financialStatus.name != "ALL") add("Status: ${filterState.financialStatus.label}")
            if (filterState.tollFilter.name != "ALL") add(filterState.tollFilter.label)
            if (filterState.searchQuery.isNotBlank()) add("Busca: \"${filterState.searchQuery}\"")
        }
        return parts.joinToString(" • ")
    }

    private fun truncateText(text: String, maxChars: Int): String {
        val clean = text.replace("\n", " ").trim()
        return if (clean.length <= maxChars) clean else clean.take(maxChars - 1) + "…"
    }

    private val localeBr = Locale("pt", "BR")
}
