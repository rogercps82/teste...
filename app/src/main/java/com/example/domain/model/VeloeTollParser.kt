package com.example.domain.model

import com.example.core.pdf.PdfExtractionResult
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class VeloeParseOutput(
    val passages: List<TollPassageDraft>,
    val unparsedLines: List<TollUnparsedLine>,
    val weekStartMs: Long,
    val weekEndMs: Long,
    val weekLabel: String,
    val reportedTotalAmount: Double? = null,
    val reportedTotalLabel: String? = null
)

/**
 * Parser determinístico local e 100% offline para extratos semanais de pedágio Veloe em PDF.
 *
 * Regras rigorosas:
 * - Preserva o nome exato da concessionária como consta no PDF (sem renomear nem abreviar).
 * - Registra apenas os campos permitidos: data, horário, concessionária, rodovia, município,
 *   valor, identificação do PDF de origem e lote.
 * - Descarta na leitura eventuais metadados proibidos do PDF (eixos, rodagem, categoria, sentido, km),
 *   sem jamais armazená-los em modelos ou banco.
 * - Captura linhas candidatas incompletas ou não interpretadas em [TollUnparsedLine] com trecho
 *   original para revisão e recuperação manual pelo usuário.
 */
object VeloeTollParser {

    private val localeBr = Locale.forLanguageTag("pt-BR")

    private val dateTimeRegex = Regex("""\b(\d{2}/\d{2}/\d{2,4})\b(?:\s*(?:[-–]|às|as)?\s*\b(\d{2}:\d{2}(?::\d{2})?)\b)?""")
    private val dateOnlyRegex = Regex("""\b(\d{2}/\d{2}/\d{2,4})\b""")
    private val timeOnlyRegex = Regex("""\b(\d{2}:\d{2}(?::\d{2})?)\b""")
    private val periodHeaderRegex = Regex(
        """(?:per[ií]odo|semana|refer[êe]ncia)\s*:?\s*(\d{2}/\d{2}/\d{2,4})\s*(?:a|at[ée]|[-–])\s*(\d{2}/\d{2}/\d{2,4})""",
        RegexOption.IGNORE_CASE
    )
    private val moneyRegex = Regex("""(?:R\$\s*)?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2})""")
    private val highwayRegex = Regex(
        """\b((?:BR|SP|MG|RJ|PR|RS|SC|ES|BA|GO|MS|MT|DF|PE|CE|PA|MA|PB|RN|AL|SE|PI|TO|RO|AC|AM|RR|AP)[-\s]?\d{2,3}(?:/[A-Z]{2})?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val namedHighwayRegex = Regex(
        """\b((?:Rod(?:ovia)?\.?|Via|Av(?:enida)?\.?|Autoestrada|Estrada)\s+[A-Za-zÀ-ÿ0-9.\- ]{3,40})""",
        RegexOption.IGNORE_CASE
    )
    private val ufSuffixRegex = Regex("""(?:\s*[-/,]\s*|\s+)([A-Z]{2})$""")
    private val plateRegex = Regex("""\b[A-Z]{3}[-\s]?\d[A-Z0-9]\d{2}\b""", RegexOption.IGNORE_CASE)
    private val kmTokenRegex = Regex("""\bkm\s*\d+(?:[.,+]\d+)?\b""", RegexOption.IGNORE_CASE)
    private val axleTokenRegex = Regex("""\b\d+\s*eixos?\b""", RegexOption.IGNORE_CASE)
    private val rodagemTokenRegex = Regex("""\b(?:rodagem\s*(?:simples|dupla)|simples|dupla)\b""", RegexOption.IGNORE_CASE)
    private val categoryTokenRegex = Regex("""\b(?:cat(?:egoria)?\.?\s*\d+|passeio|comercial|moto(?:cicleta)?|utilit[áa]rio|caminh[ãa]o|ônibus)\b""", RegexOption.IGNORE_CASE)
    private val directionTokenRegex = Regex("""\b(?:sentido\s+[A-Za-zÀ-ÿ/ ]+|(?:norte|sul|leste|oeste|capital|interior)(?:/(?:norte|sul|leste|oeste|capital|interior))?)\b""", RegexOption.IGNORE_CASE)

    private val summaryKeywords = listOf(
        "total geral",
        "total da fatura",
        "total do extrato",
        "total da semana",
        "total do periodo",
        "total do relatorio",
        "total de pedagios",
        "total pedagios",
        "total pedagio",
        "total utilizado",
        "total a pagar",
        "total pago",
        "total liquido",
        "total bruto",
        "total consolidado",
        "total de lancamentos",
        "total lancamentos",
        "totalizacao",
        "valor total",
        "valor da fatura",
        "valor do extrato",
        "valor do documento",
        "valor do fechamento",
        "valor fechado",
        "valor liquido",
        "valor bruto",
        "valor a pagar",
        "subtotal",
        "sub-total",
        "sub total",
        "saldo anterior",
        "saldo atual",
        "saldo final",
        "resumo financeiro",
        "resumo de pedagios",
        "resumo do extrato",
        "resumo semanal",
        "resumo geral",
        "resumo",
        "fechamento do relatorio",
        "fechamento financeiro",
        "fechamento da fatura",
        "fechamento",
        "consolidacao",
        "consolidado",
        "quantidade de passagens",
        "qtd. passagens",
        "qtd passagens",
        "total de passagens",
        "total passagens",
        "lancamentos futuros",
        "fatura fechada"
    )

    private val grandTotalPreferredKeywords = listOf(
        "total geral",
        "total do extrato",
        "total da fatura",
        "total da semana",
        "total do periodo",
        "total do relatorio",
        "total de pedagios",
        "total pedagios",
        "total pedagio",
        "valor total",
        "valor do documento",
        "valor do extrato",
        "valor da fatura",
        "total consolidado",
        "total a pagar",
        "total utilizado",
        "fechamento"
    )

    private val standaloneTotalLineRegex = Regex(
        """^(?:valor\s+)?total(?:\s+(?:de|do|da|dos|das|geral|semana|semanal|periodo|extrato|fatura|relatorio|pedagios?|passagens?|consolidado|utilizado|liquido|bruto|pago|a\s+pagar|fechado))*\s*(?:\([^)]*\))?\s*[:\-–]?\s*(?:r\$\s*)?(?:\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2})?\s*$"""
    )

    private val standaloneMoneyOnlyRegex = Regex(
        """^\s*(?:r\$\s*)?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+,\d{2})\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val periodDateRangeLineRegex = Regex(
        """^\s*\d{2}/\d{2}/\d{2,4}\s*(?:a|at[ée]|[-–])\s*\d{2}/\d{2}/\d{2,4}\b"""
    )

    private val headerKeywords = listOf(
        "data",
        "hora",
        "horário",
        "horario",
        "concessionária",
        "concessionaria",
        "rodovia",
        "município",
        "municipio",
        "cidade",
        "valor",
        "praça",
        "praca",
        "estabelecimento"
    )

    fun buildDocumentDraft(
        extraction: PdfExtractionResult,
        sourceUriString: String = "",
        existingBatches: List<TollImportBatchEntity>,
        existingEntries: List<TollEntryEntity>,
        batchIndexOffset: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): TollImportDocumentDraft {
        val batchCode = generateBatchCode(
            nowMs = nowMs,
            existingCount = existingBatches.size + batchIndexOffset,
            fileName = extraction.fileName
        )

        if (extraction.isImageOnlyOrEmptyText) {
            return TollImportDocumentDraft(
                sourceFileName = extraction.fileName,
                sourceUriString = sourceUriString,
                fileSha256 = extraction.sha256,
                tempCachedPdfPath = extraction.tempPdfFile?.absolutePath.orEmpty(),
                pageCount = extraction.pageCount,
                batchCode = batchCode,
                weekStartMs = startOfDay(nowMs),
                weekEndMs = endOfDay(nowMs),
                weekLabel = "Sem texto extraível",
                status = TollDocumentStatus.FAILED_IMAGE_ONLY,
                errorMessage = "O PDF '${extraction.fileName}' (${extraction.pageCount} pág.) não possui texto selecionável extraível (documento escaneado ou em imagem). O AUTOVEX 2.0 não executa OCR local para evitar leitura imprecisa."
            )
        }

        val parsed = parseExtraction(extraction)
        val duplicateMatch = findDuplicateBatchCandidate(
            extractionSha256 = extraction.sha256,
            passages = parsed.passages,
            existingBatches = existingBatches,
            existingEntries = existingEntries
        )
        val duplicateFileBatch = duplicateMatch?.batch

        val annotatedPassages = annotateDuplicates(
            drafts = parsed.passages,
            existingEntries = existingEntries
        )

        val status = when {
            annotatedPassages.isEmpty() && parsed.unparsedLines.isNotEmpty() ->
                TollDocumentStatus.WARNING_UNPARSED
            annotatedPassages.isEmpty() ->
                TollDocumentStatus.FAILED_NO_PASSAGES
            duplicateFileBatch != null ->
                TollDocumentStatus.WARNING_DUPLICATE_FILE
            parsed.unparsedLines.isNotEmpty() ->
                TollDocumentStatus.WARNING_UNPARSED
            else ->
                TollDocumentStatus.READY
        }

        val errorMsg = when (status) {
            TollDocumentStatus.FAILED_NO_PASSAGES ->
                "Nenhuma passagem de pedágio Veloe foi reconhecida em '${extraction.fileName}' (${extraction.pageCount} pág.)."
            TollDocumentStatus.WARNING_DUPLICATE_FILE ->
                "${duplicateMatch?.reason ?: "Documento já importado no lote ${duplicateFileBatch?.batchCode}."} Revise antes de confirmar."
            else -> null
        }

        return TollImportDocumentDraft(
            sourceFileName = extraction.fileName,
            sourceUriString = sourceUriString,
            fileSha256 = extraction.sha256,
            tempCachedPdfPath = extraction.tempPdfFile?.absolutePath.orEmpty(),
            pageCount = extraction.pageCount,
            batchCode = batchCode,
            weekStartMs = parsed.weekStartMs,
            weekEndMs = parsed.weekEndMs,
            weekLabel = parsed.weekLabel,
            status = status,
            errorMessage = errorMsg,
            passages = annotatedPassages,
            unparsedLines = parsed.unparsedLines,
            existingBatchConflictCode = duplicateFileBatch?.batchCode,
            reportedTotalAmount = parsed.reportedTotalAmount,
            reportedTotalLabel = parsed.reportedTotalLabel
        )
    }

    data class DuplicateBatchMatch(
        val batch: TollImportBatchEntity,
        val reason: String,
        val batchPassagesCount: Int
    )

    fun findDuplicateBatchCandidate(
        extractionSha256: String,
        passages: List<TollPassageDraft>,
        existingBatches: List<TollImportBatchEntity>,
        existingEntries: List<TollEntryEntity>
    ): DuplicateBatchMatch? {
        if (existingBatches.isEmpty()) return null
        val entriesByBatch = existingEntries.filter { it.batchId != null }.groupBy { it.batchId!! }

        if (extractionSha256.isNotBlank()) {
            val hashMatch = existingBatches.firstOrNull {
                it.sourceFileSha256.isNotBlank() &&
                    it.sourceFileSha256.equals(extractionSha256, ignoreCase = true)
            }
            if (hashMatch != null) {
                return DuplicateBatchMatch(
                    batch = hashMatch,
                    reason = "Arquivo PDF com conteúdo idêntico (hash SHA-256) ao lote ${hashMatch.batchCode}.",
                    batchPassagesCount = entriesByBatch[hashMatch.id]?.size ?: 0
                )
            }
        }

        if (passages.isEmpty()) return null
        val draftSignatures = passages.map {
            buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount)
        }.toSet()
        if (draftSignatures.isEmpty()) return null

        var bestMatch: DuplicateBatchMatch? = null
        var bestOverlapRatio = 0.0
        existingBatches.forEach { batch ->
            val batchEntries = entriesByBatch[batch.id].orEmpty()
            if (batchEntries.isNotEmpty()) {
                val batchSignatures = batchEntries.map {
                    buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount)
                }.toSet()
                val overlapCount = draftSignatures.count { it in batchSignatures }
                val overlapRatio = overlapCount.toDouble() / draftSignatures.size.toDouble()
                val reverseRatio = overlapCount.toDouble() / batchSignatures.size.coerceAtLeast(1).toDouble()
                val isEquivalent = overlapCount == draftSignatures.size ||
                    (overlapCount >= 2 && overlapRatio >= 0.85 && reverseRatio >= 0.70)
                if (isEquivalent && overlapRatio > bestOverlapRatio) {
                    bestOverlapRatio = overlapRatio
                    bestMatch = DuplicateBatchMatch(
                        batch = batch,
                        reason = "$overlapCount de ${draftSignatures.size} passagem(ns) idêntica(s) já cadastrada(s) no lote ${batch.batchCode}.",
                        batchPassagesCount = batchEntries.size
                    )
                }
            }
        }
        return bestMatch
    }

    fun parseExtraction(extraction: PdfExtractionResult): VeloeParseOutput {
        val passages = mutableListOf<TollPassageDraft>()
        val unparsed = mutableListOf<TollUnparsedLine>()

        var explicitPeriodStart: Long? = null
        var explicitPeriodEnd: Long? = null
        var reportedTotalAmount: Double? = null
        var reportedTotalLabel: String? = null
        var reportedTotalPriority = -1

        extraction.pages.forEach { page ->
            val rawLines = page.text
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .lines()

            // Verifica cabeçalho explícito de período semanal
            rawLines.forEach { rawLine ->
                if (explicitPeriodStart == null) {
                    val periodMatch = periodHeaderRegex.find(rawLine)
                    if (periodMatch != null) {
                        explicitPeriodStart = parseDateMillis(periodMatch.groupValues[1], "00:00")
                        explicitPeriodEnd = parseDateMillis(periodMatch.groupValues[2], "23:59")
                    }
                }
            }

            var pendingSummaryLabel: String? = null
            var index = 0
            while (index < rawLines.size) {
                val rawLine = rawLines[index].trim()
                val lineNumber = index + 1
                if (rawLine.isBlank()) {
                    index++
                    continue
                }

                // Se a linha anterior foi apenas o rótulo de um total (ex.: "Total do Extrato:")
                // e a linha atual traz somente o valor monetário, captura como referência e não como passagem.
                if (pendingSummaryLabel != null) {
                    val moneyOnly = standaloneMoneyOnlyRegex.find(rawLine)
                    if (moneyOnly != null) {
                        val value = extractTrailingMoney(rawLine)?.first
                        if (value != null && value > 0.0) {
                            val priority = scoreSummaryTotalPriority(pendingSummaryLabel)
                            if (priority >= reportedTotalPriority) {
                                reportedTotalAmount = value
                                reportedTotalLabel = pendingSummaryLabel
                                reportedTotalPriority = priority
                            }
                        }
                        pendingSummaryLabel = null
                        index++
                        continue
                    }
                    pendingSummaryLabel = null
                }

                if (isFinancialSummaryOrClosingLine(rawLine)) {
                    val value = extractTrailingMoney(rawLine)?.first
                    if (value != null && value > 0.0) {
                        val priority = scoreSummaryTotalPriority(rawLine)
                        if (priority >= reportedTotalPriority) {
                            reportedTotalAmount = value
                            reportedTotalLabel = rawLine.take(60)
                            reportedTotalPriority = priority
                        }
                    } else if (!normalizeForComparison(rawLine).contains("subtotal") &&
                        !normalizeForComparison(rawLine).contains("saldo anterior")
                    ) {
                        pendingSummaryLabel = rawLine.take(60)
                    }
                    index++
                    continue
                }

                if (isBoilerplateOrHeaderLine(rawLine)) {
                    index++
                    continue
                }

                val hasDateAtStart = dateOnlyRegex.find(rawLine)?.range?.first?.let { it <= 6 } ?: false
                if (hasDateAtStart) {
                    // Tenta interpretar a linha isoladamente primeiro; se faltar valor/dados, combina até 2 linhas seguintes (quebra de linha no PDF)
                    var combinedText = rawLine
                    var consumedExtraLines = 0
                    val singleLineAttempt = tryParsePassageBlock(
                        blockText = combinedText,
                        pageNumber = page.pageNumber,
                        lineNumber = lineNumber,
                        sourcePdfName = extraction.fileName
                    )

                    if (singleLineAttempt.passage != null) {
                        passages.add(singleLineAttempt.passage)
                        index++
                        continue
                    }

                    // Tenta mesclar linhas subsequentes que não iniciam nova data nem sejam cabeçalho/rodapé
                    while (consumedExtraLines < 2 && index + consumedExtraLines + 1 < rawLines.size) {
                        val nextRaw = rawLines[index + consumedExtraLines + 1].trim()
                        if (nextRaw.isBlank() ||
                            isFinancialSummaryOrClosingLine(nextRaw) ||
                            isBoilerplateOrHeaderLine(nextRaw) ||
                            (dateOnlyRegex.find(nextRaw)?.range?.first?.let { it <= 6 } == true)
                        ) {
                            break
                        }
                        combinedText = "$combinedText   $nextRaw"
                        consumedExtraLines++
                        val mergedAttempt = tryParsePassageBlock(
                            blockText = combinedText,
                            pageNumber = page.pageNumber,
                            lineNumber = lineNumber,
                            sourcePdfName = extraction.fileName
                        )
                        if (mergedAttempt.passage != null) {
                            passages.add(mergedAttempt.passage)
                            index += (consumedExtraLines + 1)
                            consumedExtraLines = -1
                            break
                        }
                    }

                    if (consumedExtraLines == -1) {
                        continue
                    }

                    // Falhou mesmo após mesclar continuações -> registra linha incompleta para revisão manual
                    val finalAttempt = tryParsePassageBlock(
                        blockText = combinedText,
                        pageNumber = page.pageNumber,
                        lineNumber = lineNumber,
                        sourcePdfName = extraction.fileName
                    )
                    finalAttempt.unparsed?.let { unparsed.add(it) }
                    index += (consumedExtraLines + 1)
                    continue
                }

                // Linha sem data no início, mas com indícios de passagem de pedágio (valor monetário ou rodovia/praça)
                if (looksLikeOrphanPassageCandidate(rawLine)) {
                    val partialMoney = extractTrailingMoney(rawLine)?.first
                    val partialHighway = highwayRegex.find(rawLine)?.value?.uppercase(Locale.ROOT).orEmpty()
                    unparsed.add(
                        TollUnparsedLine(
                            pageNumber = page.pageNumber,
                            lineNumber = lineNumber,
                            rawText = rawLine,
                            reason = "Linha com indício de pedágio sem data/horário completos.",
                            partialHighway = partialHighway,
                            partialAmount = partialMoney
                        )
                    )
                }
                index++
            }
        }

        val minPassageTs = passages.minOfOrNull { it.passageTimestamp }
        val maxPassageTs = passages.maxOfOrNull { it.passageTimestamp }

        val resolvedStart = explicitPeriodStart
            ?: minPassageTs?.let { startOfDay(it) }
            ?: startOfDay(System.currentTimeMillis())
        val resolvedEnd = explicitPeriodEnd
            ?: maxPassageTs?.let { endOfDay(it) }
            ?: endOfDay(resolvedStart)

        val orderedStart = minOf(resolvedStart, resolvedEnd)
        val orderedEnd = maxOf(resolvedStart, resolvedEnd)
        val weekLabel = buildWeekLabel(orderedStart, orderedEnd)

        return VeloeParseOutput(
            passages = passages,
            unparsedLines = unparsed,
            weekStartMs = orderedStart,
            weekEndMs = orderedEnd,
            weekLabel = weekLabel,
            reportedTotalAmount = reportedTotalAmount,
            reportedTotalLabel = reportedTotalLabel
        )
    }

    fun annotateDuplicates(
        drafts: List<TollPassageDraft>,
        existingEntries: List<TollEntryEntity>,
        otherBatchDrafts: List<TollPassageDraft> = emptyList()
    ): List<TollPassageDraft> {
        val seenInSamePdf = mutableMapOf<String, Int>()
        val existingBySignature = existingEntries.associateBy {
            buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount)
        }
        val otherBatchSignatures = otherBatchDrafts.map { buildSignature(it.dateText, it.timeText, it.concessionaire, it.amount) }.toSet()

        return drafts.map { draft ->
            val signature = buildSignature(draft.dateText, draft.timeText, draft.concessionaire, draft.amount)
            val firstSeenPage = seenInSamePdf[signature]
            val existingMatch = existingBySignature[signature]
            when {
                existingMatch != null -> {
                    val originText = if (existingMatch.entryOrigin == "MANUAL") {
                        "em lançamento manual anterior"
                    } else {
                        "no lote ${existingMatch.batchCode} (${existingMatch.sourcePdfName})"
                    }
                    draft.copy(
                        duplicateStatus = TollDuplicateStatus.EXISTING_DB,
                        duplicateNote = "Passagem idêntica já cadastrada $originText.",
                        isSelectedToSave = false
                    )
                }
                signature in otherBatchSignatures -> {
                    draft.copy(
                        duplicateStatus = TollDuplicateStatus.EXISTING_DB,
                        duplicateNote = "Passagem repetida em outro PDF selecionado neste lote.",
                        isSelectedToSave = false
                    )
                }
                firstSeenPage != null -> {
                    draft.copy(
                        duplicateStatus = TollDuplicateStatus.INTRA_PDF,
                        duplicateNote = "Linha repetida neste PDF (já aparece na pág. $firstSeenPage).",
                        isSelectedToSave = false
                    )
                }
                else -> {
                    seenInSamePdf[signature] = draft.pageNumber
                    draft.copy(
                        duplicateStatus = TollDuplicateStatus.NONE,
                        duplicateNote = null
                    )
                }
            }
        }
    }

    fun buildSignature(
        dateText: String,
        timeText: String,
        concessionaire: String,
        amount: Double
    ): String {
        val normDate = normalizeDateText(dateText)
        val normTime = normalizeTimeText(timeText).take(5)
        val normConc = normalizeForComparison(concessionaire)
        val cents = (amount * 100.0).roundToLong()
        return "$normDate|$normTime|$normConc|$cents"
    }

    fun parsePassageTimestamp(dateText: String, timeText: String): Long? {
        return parseDateMillis(dateText.trim(), timeText.trim().ifBlank { "12:00" })
    }

    fun normalizeDateText(rawDate: String): String {
        val trimmed = rawDate.trim()
        val parts = trimmed.split("/")
        if (parts.size != 3) return trimmed
        val dd = parts[0].padStart(2, '0')
        val mm = parts[1].padStart(2, '0')
        val yy = if (parts[2].length == 2) "20${parts[2]}" else parts[2]
        return "$dd/$mm/$yy"
    }

    fun normalizeTimeText(rawTime: String): String {
        val trimmed = rawTime.trim()
        if (trimmed.isBlank()) return "00:00"
        val parts = trimmed.split(":")
        return when (parts.size) {
            2 -> "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}"
            3 -> "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}:${parts[2].padStart(2, '0')}"
            else -> trimmed
        }
    }

    private data class ParseAttempt(
        val passage: TollPassageDraft? = null,
        val unparsed: TollUnparsedLine? = null
    )

    private fun tryParsePassageBlock(
        blockText: String,
        pageNumber: Int,
        lineNumber: Int,
        sourcePdfName: String
    ): ParseAttempt {
        val dtMatch = dateTimeRegex.find(blockText)
            ?: return ParseAttempt(
                unparsed = TollUnparsedLine(
                    pageNumber = pageNumber,
                    lineNumber = lineNumber,
                    rawText = blockText,
                    reason = "Data não identificada na linha."
                )
            )

        val rawDate = dtMatch.groupValues[1]
        val normalizedDate = normalizeDateText(rawDate)
        var rawTime = dtMatch.groupValues.getOrNull(2).orEmpty()

        var remainder = blockText.removeRange(dtMatch.range).trim()
        if (rawTime.isBlank()) {
            val timeMatch = timeOnlyRegex.find(remainder)
            if (timeMatch != null && timeMatch.range.first <= 10) {
                rawTime = timeMatch.groupValues[1]
                remainder = remainder.removeRange(timeMatch.range).trim()
            }
        }
        val normalizedTime = if (rawTime.isNotBlank()) normalizeTimeText(rawTime) else ""

        // Extrai valor monetário ao final (ou última ocorrência válida)
        val moneyExtracted = extractTrailingMoney(remainder)
        val amount = moneyExtracted?.first
        if (amount == null || !amount.isFinite() || amount <= 0.0) {
            val partialHw = highwayRegex.find(remainder)?.value?.uppercase(Locale.ROOT).orEmpty()
            return ParseAttempt(
                unparsed = TollUnparsedLine(
                    pageNumber = pageNumber,
                    lineNumber = lineNumber,
                    rawText = blockText,
                    reason = "Valor monetário (R$) ausente ou inválido.",
                    partialDateText = normalizedDate,
                    partialTimeText = normalizedTime,
                    partialHighway = partialHw
                )
            )
        }
        remainder = moneyExtracted.second

        // Remove colunas/metadados proibidos do trecho restante antes de separar concessionária, rodovia e município
        val sanitizedMiddle = stripForbiddenAndNoiseTokens(remainder)

        val (concessionaire, highway, municipality) = extractLocationColumns(sanitizedMiddle)

        if (normalizedTime.isBlank()) {
            return ParseAttempt(
                unparsed = TollUnparsedLine(
                    pageNumber = pageNumber,
                    lineNumber = lineNumber,
                    rawText = blockText,
                    reason = "Horário da passagem não identificado.",
                    partialDateText = normalizedDate,
                    partialTimeText = "",
                    partialConcessionaire = concessionaire,
                    partialHighway = highway,
                    partialMunicipality = municipality,
                    partialAmount = amount
                )
            )
        }

        val timestamp = parseDateMillis(normalizedDate, normalizedTime)
        if (timestamp == null) {
            return ParseAttempt(
                unparsed = TollUnparsedLine(
                    pageNumber = pageNumber,
                    lineNumber = lineNumber,
                    rawText = blockText,
                    reason = "Data/horário inválido ($normalizedDate $normalizedTime).",
                    partialDateText = normalizedDate,
                    partialTimeText = normalizedTime,
                    partialConcessionaire = concessionaire,
                    partialHighway = highway,
                    partialMunicipality = municipality,
                    partialAmount = amount
                )
            )
        }

        if (concessionaire.isBlank() || (highway.isBlank() && municipality.isBlank())) {
            val missingParts = buildList {
                if (concessionaire.isBlank()) add("concessionária")
                if (highway.isBlank() && municipality.isBlank()) add("rodovia/município")
            }.joinToString(" e ")
            return ParseAttempt(
                unparsed = TollUnparsedLine(
                    pageNumber = pageNumber,
                    lineNumber = lineNumber,
                    rawText = blockText,
                    reason = "Linha incompleta: não foi possível identificar $missingParts.",
                    partialDateText = normalizedDate,
                    partialTimeText = normalizedTime,
                    partialConcessionaire = concessionaire,
                    partialHighway = highway,
                    partialMunicipality = municipality,
                    partialAmount = amount
                )
            )
        }

        return ParseAttempt(
            passage = TollPassageDraft(
                pageNumber = pageNumber,
                passageTimestamp = timestamp,
                dateText = normalizedDate,
                timeText = normalizedTime,
                concessionaire = concessionaire,
                highway = highway.ifBlank { "Não informada" },
                municipality = municipality.ifBlank { "Não informado" },
                amount = amount,
                sourcePdfName = sourcePdfName
            )
        )
    }

    private fun extractTrailingMoney(text: String): Pair<Double, String>? {
        val matches = moneyRegex.findAll(text).toList()
        if (matches.isEmpty()) return null
        val last = matches.last()
        // Garante que o valor está próximo do final ou separado como coluna
        val rawNumber = last.groupValues[1]
            .replace(".", "")
            .replace(",", ".")
        val parsed = rawNumber.toDoubleOrNull() ?: return null
        val cleaned = (text.substring(0, last.range.first) + " " + text.substring(last.range.last + 1)).trim()
        return parsed to cleaned
    }

    private fun stripForbiddenAndNoiseTokens(raw: String): String {
        var cleaned = raw
            .replace(plateRegex, " | ")
            .replace(kmTokenRegex, " | ")
            .replace(axleTokenRegex, " | ")
            .replace(rodagemTokenRegex, " | ")
            .replace(categoryTokenRegex, " | ")
            .replace(directionTokenRegex, " | ")
            .replace(Regex("""\bPed[áa]gio\b""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\bTag\s*[:#-]?\s*\d+\b""", RegexOption.IGNORE_CASE), " ")
        cleaned = cleaned.replace(Regex("""\s{3,}|\t+|;+"""), " | ")
        return cleaned.trim().trim('|', '-', '/', ' ')
    }

    private fun extractLocationColumns(middle: String): Triple<String, String, String> {
        // Caso 1: texto possui separadores de coluna explícitos (" | ")
        val explicitColumns = middle
            .split("|")
            .map { cleanColumnText(it) }
            .filter { it.isNotBlank() }

        if (explicitColumns.size >= 3) {
            val concessionaire = explicitColumns[0]
            var highway = ""
            var municipality = ""

            val remaining = explicitColumns.drop(1)
            val hwCandidateIndex = remaining.indexOfFirst { containsHighwayCode(it) }
            if (hwCandidateIndex >= 0) {
                val hwChunk = remaining[hwCandidateIndex]
                val splitHwMuni = splitHighwayAndMunicipality(hwChunk)
                highway = splitHwMuni.first
                municipality = splitHwMuni.second
                if (municipality.isBlank()) {
                    municipality = remaining
                        .filterIndexed { idx, _ -> idx != hwCandidateIndex }
                        .joinToString(" - ")
                }
            } else {
                highway = remaining[0]
                municipality = remaining.drop(1).joinToString(" - ")
            }
            return Triple(
                concessionaire,
                highway,
                stripUfSuffix(municipality)
            )
        }

        if (explicitColumns.size == 2) {
            val col0 = explicitColumns[0]
            val col1 = explicitColumns[1]
            val hwMatchInCol1 = highwayRegex.find(col1)
            val hwMatchInCol0 = highwayRegex.find(col0)
            return when {
                hwMatchInCol1 != null -> {
                    val (hw, muni) = splitHighwayAndMunicipality(col1)
                    Triple(col0, hw, stripUfSuffix(muni))
                }
                hwMatchInCol0 != null -> {
                    val (conc, hw) = splitConcessionaireAndHighway(col0)
                    Triple(conc, hw, stripUfSuffix(col1))
                }
                else -> {
                    Triple(col0, "", stripUfSuffix(col1))
                }
            }
        }

        // Caso 2: linha separada por espaços simples onde buscamos padrão de rodovia (ex: SP-330, BR-116)
        val singleBlock = explicitColumns.firstOrNull().orEmpty()
        if (singleBlock.isBlank()) return Triple("", "", "")

        val hwMatch = highwayRegex.find(singleBlock)
        if (hwMatch != null) {
            val beforeHw = cleanColumnText(singleBlock.substring(0, hwMatch.range.first))
            val hwCode = hwMatch.groupValues[1].uppercase(Locale.ROOT).replace(Regex("""\s+"""), "-")
            val afterHw = cleanColumnText(singleBlock.substring(hwMatch.range.last + 1))

            // Se beforeHw termina com "Rodovia X (" ou similar, mantém no campo rodovia
            val parenStart = beforeHw.lastIndexOf('(')
            val (conc, hw) = if (parenStart > 0 && afterHw.startsWith(")")) {
                val rodPrefix = beforeHw.substring(0, parenStart).trim()
                val possibleName = rodPrefix.split(Regex("""\s{2,}|\s[-–]\s"""))
                if (possibleName.size >= 2) {
                    cleanColumnText(possibleName.dropLast(1).joinToString(" - ")) to
                        cleanColumnText("${possibleName.last()} ($hwCode)")
                } else {
                    beforeHw to hwCode
                }
            } else {
                beforeHw to hwCode
            }

            val muniClean = stripUfSuffix(afterHw.removePrefix(")").trim().trim('-', '/', ' '))
            return Triple(conc, hw, muniClean)
        }

        // Caso 3: rodovia nomeada ("Rod. Castello Branco", "Via Dutra") sem código sigla+número
        val namedMatch = namedHighwayRegex.find(singleBlock)
        if (namedMatch != null) {
            val beforeNamed = cleanColumnText(singleBlock.substring(0, namedMatch.range.first))
            val hwText = cleanColumnText(namedMatch.groupValues[1])
            val afterNamed = cleanColumnText(singleBlock.substring(namedMatch.range.last + 1))
            if (beforeNamed.isNotBlank()) {
                return Triple(beforeNamed, hwText, stripUfSuffix(afterNamed))
            }
        }

        // Fallback por separadores " - " ou " / "
        val dashParts = singleBlock.split(Regex("""\s+[-–/]\s+""")).map { cleanColumnText(it) }.filter { it.isNotBlank() }
        return when {
            dashParts.size >= 3 -> Triple(dashParts[0], dashParts[1], stripUfSuffix(dashParts.drop(2).joinToString(" - ")))
            dashParts.size == 2 -> Triple(dashParts[0], "", stripUfSuffix(dashParts[1]))
            else -> Triple(singleBlock, "", "")
        }
    }

    private fun splitHighwayAndMunicipality(text: String): Pair<String, String> {
        val hwMatch = highwayRegex.find(text)
        if (hwMatch != null) {
            val hwCode = hwMatch.groupValues[1].uppercase(Locale.ROOT).replace(Regex("""\s+"""), "-")
            val before = cleanColumnText(text.substring(0, hwMatch.range.first))
            val after = cleanColumnText(text.substring(hwMatch.range.last + 1))
            val fullHw = if (before.contains("Rod", ignoreCase = true) || before.contains("Via", ignoreCase = true)) {
                "$before $hwCode".trim()
            } else {
                hwCode
            }
            val muni = after.ifBlank {
                if (fullHw == hwCode) before else ""
            }
            return fullHw to muni
        }
        val parts = text.split(Regex("""\s+[-/]\s+""")).map { cleanColumnText(it) }.filter { it.isNotBlank() }
        return if (parts.size >= 2) {
            parts[0] to parts.drop(1).joinToString(" - ")
        } else {
            text to ""
        }
    }

    private fun splitConcessionaireAndHighway(text: String): Pair<String, String> {
        val hwMatch = highwayRegex.find(text) ?: return text to ""
        val before = cleanColumnText(text.substring(0, hwMatch.range.first))
        val hw = hwMatch.groupValues[1].uppercase(Locale.ROOT).replace(Regex("""\s+"""), "-")
        return before to hw
    }

    private fun containsHighwayCode(text: String): Boolean = highwayRegex.containsMatchIn(text)

    private fun cleanColumnText(text: String): String {
        return text
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('|', '-', '/', ',', ';')
            .trim()
    }

    private fun stripUfSuffix(municipality: String): String {
        val cleaned = cleanColumnText(municipality)
        if (cleaned.isBlank()) return ""
        val match = ufSuffixRegex.find(cleaned)
        return if (match != null && cleaned.length > 4) {
            cleanColumnText(cleaned.substring(0, match.range.first))
        } else {
            cleaned
        }
    }

    private fun isFinancialSummaryOrClosingLine(line: String): Boolean {
        val lower = normalizeForComparison(line)
        if (lower.isBlank()) return false

        // Uma transação individual real possui data + horário + rodovia/concessionária;
        // linhas de resumo/fechamento normalmente não possuem horário (nem placa/rodovia).
        val hasTime = timeOnlyRegex.containsMatchIn(line)
        val hasHighway = highwayRegex.containsMatchIn(line)

        if (summaryKeywords.any { lower.contains(it) }) {
            // Se contiver data, horário E rodovia juntos, trata como possível linha real (proteção contra falsos positivos).
            if (hasTime && hasHighway && dateOnlyRegex.containsMatchIn(line)) {
                return false
            }
            return true
        }

        if (standaloneTotalLineRegex.matches(lower)) {
            return true
        }

        // Linha de fechamento que começa com "Total ..." (ex.: "Total (18 passagens) R$ 210,00")
        if (lower.startsWith("total ") && !hasTime && !hasHighway) {
            return true
        }

        // Linha de período + resumo financeiro (ex.: "01/04/2026 a 07/04/2026   R$ 142,80")
        if (periodDateRangeLineRegex.containsMatchIn(line) && !hasTime && !hasHighway) {
            return true
        }

        return false
    }

    private fun scoreSummaryTotalPriority(line: String): Int {
        val lower = normalizeForComparison(line)
        return when {
            lower.contains("subtotal") || lower.contains("saldo anterior") || lower.contains("saldo atual") -> 0
            grandTotalPreferredKeywords.any { lower.contains(it) } -> 2
            lower.startsWith("total") || lower.contains("fechamento") -> 1
            else -> 0
        }
    }

    private fun isBoilerplateOrHeaderLine(line: String): Boolean {
        val lower = normalizeForComparison(line)
        if (isFinancialSummaryOrClosingLine(line)) return true
        if (Regex("""^p[aá]gina\s+\d+(?:\s*(?:de|/)\s*\d+)?$""").matches(lower)) return true
        if (Regex("""^\d+\s*/\s*\d+$""").matches(lower)) return true

        val matchedHeaderTerms = headerKeywords.count { lower.contains(normalizeForComparison(it)) }
        if (matchedHeaderTerms >= 3) return true
        if (lower.startsWith("veloe") && !moneyRegex.containsMatchIn(line)) return true
        if (lower.contains("cnpj") || lower.contains("razão social") || lower.contains("razao social")) return true
        if (lower.startsWith("período") || lower.startsWith("periodo") || lower.startsWith("extrato")) return true
        return false
    }

    private fun looksLikeOrphanPassageCandidate(line: String): Boolean {
        if (isFinancialSummaryOrClosingLine(line)) return false
        val lower = normalizeForComparison(line)
        if (line.length < 8) return false
        val hasCurrency = moneyRegex.containsMatchIn(line)
        val hasHighway = highwayRegex.containsMatchIn(line)
        val hasTime = timeOnlyRegex.containsMatchIn(line)
        val hasTollWord = lower.contains("pedagio") || lower.contains("praca") || lower.contains("concession")
        val hasNamedRoad = namedHighwayRegex.containsMatchIn(line)
        return (hasCurrency && (hasHighway || hasTollWord || hasNamedRoad || hasTime)) ||
            (hasHighway && hasTollWord) ||
            (hasTime && hasHighway)
    }

    private fun parseDateMillis(dateStr: String, timeStr: String): Long? {
        val normDate = normalizeDateText(dateStr)
        val normTime = normalizeTimeText(timeStr)
        val patterns = listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm")
        for (pattern in patterns) {
            val sdf = SimpleDateFormat(pattern, localeBr).apply {
                isLenient = false
            }
            val parsed = runCatching { sdf.parse("$normDate $normTime") }.getOrNull()
            if (parsed != null) return parsed.time
        }
        return null
    }

    private fun buildWeekLabel(startMs: Long, endMs: Long): String {
        val shortFmt = SimpleDateFormat("dd/MM", localeBr)
        val fullFmt = SimpleDateFormat("dd/MM/yyyy", localeBr)
        val startStr = shortFmt.format(Date(startMs))
        val endStr = fullFmt.format(Date(endMs))
        return if (startStr == endStr.take(5)) {
            "Sem. $endStr"
        } else {
            "Sem. $startStr – $endStr"
        }
    }

    private fun generateBatchCode(nowMs: Long, existingCount: Int, fileName: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMs))
        val seq = (existingCount + 1).toString().padStart(3, '0')
        val suffix = abs(fileName.hashCode() % 100).toString().padStart(2, '0')
        return "VEL-$stamp-$seq-$suffix"
    }

    private fun startOfDay(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun endOfDay(ts: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = ts
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    private fun normalizeForComparison(text: String): String {
        val decomposed = Normalizer.normalize(text.trim().lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
            .replace(Regex("""\s+"""), " ")
    }
}
