package com.example.domain.model

import com.example.database.entity.TollEntryEntity
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class TollPaymentMethod(val label: String) {
    DINHEIRO("Dinheiro"),
    DEBIT_CARD("Cartão de débito"),
    CREDIT_CARD("Cartão de crédito"),
    PIX("PIX"),
    OUTRO("Outro");

    companion object {
        fun fromLabel(raw: String): TollPaymentMethod? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            return entries.firstOrNull {
                it.name.equals(trimmed, ignoreCase = true) ||
                    it.label.equals(trimmed, ignoreCase = true)
            }
        }
    }
}

enum class TollOcrFailureReason(val diagnosticMessage: String) {
    ACCESS_FAILED("Não foi possível acessar a imagem selecionada. Tente selecionar novamente."),
    UNSUPPORTED_FORMAT("O formato desta imagem não é compatível com o reconhecimento automático. Selecione uma imagem JPEG ou PNG."),
    DECODE_FAILED("Não foi possível processar a imagem selecionada. Tente utilizar outra fotografia."),
    NO_TEXT_RECOGNIZED("Nenhum texto foi identificado no ticket. Tente uma fotografia mais nítida, com melhor iluminação e enquadramento."),
    TEXT_WITHOUT_FIELDS("O texto do ticket foi reconhecido, mas não foi possível identificar automaticamente os dados da passagem. Você pode preencher os campos manualmente."),
    PARTIAL_RECOGNITION("Reconhecimento parcial: alguns dados foram identificados, mas outros precisam ser preenchidos ou conferidos."),
    LOW_LEGIBILITY("Não foi possível ler o ticket com clareza. Tente outra fotografia, evitando reflexos, sombras e desfoque."),
    TECHNICAL_FAILURE("O reconhecimento automático apresentou uma falha técnica. Você pode continuar preenchendo os dados manualmente ou tentar novamente."),
    INDETERMINATE("Não foi possível concluir o reconhecimento automático. A causa não pôde ser identificada. Você pode continuar manualmente ou tentar novamente.")
}

enum class TollOcrStatus(val label: String) {
    IDLE(""),
    PREPARING_IMAGE("Preparando imagem..."),
    READING_TEXT("Realizando leitura..."),
    COMPLETED("Leitura concluída"),
    NEEDS_REVIEW("Alguns dados precisam de revisão"),
    FAILED("Não foi possível reconhecer os dados")
}

enum class TollManualField(val label: String) {
    DATE("Data"),
    TIME("Horário"),
    HIGHWAY("Rodovia"),
    PLAZA("Praça de pedágio"),
    CONCESSIONAIRE("Concessionária"),
    AMOUNT("Valor pago")
}

/**
 * Resultado estruturado da leitura OCR do ticket de pedágio com diagnóstico inteligente.
 * Por privacidade e conformidade, não armazena URI da imagem, Bitmap nem texto bruto integral.
 */
data class TollTicketOcrResult(
    val status: TollOcrStatus,
    val failureReason: TollOcrFailureReason? = null,
    val diagnosticMessage: String = "",
    val imageAccessed: Boolean = false,
    val decodeCompleted: Boolean = false,
    val ocrExecuted: Boolean = false,
    val textIdentified: Boolean = false,
    val recognizedLinesCount: Int = 0,
    val identifiedFieldsCount: Int = 0,
    val dateText: String = "",
    val timeText: String = "",
    val highway: String = "",
    val plaza: String = "",
    val concessionaire: String = "",
    val amountText: String = "",
    val paymentMethodHint: TollPaymentMethod? = null,
    val fieldsNeedingReview: Set<TollManualField> = emptySet()
)

object TollTicketTextParser {

    private val localeBr = Locale.forLanguageTag("pt-BR")

    private val dateRegex = Regex("""\b(\d{2}[/-]\d{2}[/-]\d{2,4})\b""")
    private val timeRegex = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)(?::[0-5]\d)?\b""")
    private val highwayRegex = Regex(
        """\b((?:BR|SP|MG|RJ|PR|RS|SC|ES|BA|GO|MS|MT|DF|PE|CE|PA|MA|PB|RN|AL|SE|PI|TO|RO|AC|AM|RR|AP)[-\s]?\d{2,3}(?:/[A-Z]{2})?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val namedHighwayRegex = Regex(
        """\b((?:Rod(?:ovia)?\.?|Via|Autoestrada)\s+[A-Za-zÀ-ÿ0-9.\- ]{3,35})""",
        RegexOption.IGNORE_CASE
    )
    private val explicitPlazaRegex = Regex(
        """(?:pra[çc]a(?:\s+de\s+ped[áa]gio)?|p[çc]a\.?(?:\s+ped[áa]gio)?)\s*[:\-–]?\s*([A-Za-zÀ-ÿ0-9.\- /]{3,45})""",
        RegexOption.IGNORE_CASE
    )
    private val explicitConcRegex = Regex(
        """(?:concession[áa]ria|empresa|operadora)\s*[:\-–]?\s*([A-Za-zÀ-ÿ0-9.&/\- ]{3,50})""",
        RegexOption.IGNORE_CASE
    )
    private val explicitAmountLineRegex = Regex(
        """(?:valor(?:\s+pago)?|total(?:\s+a\s+pagar)?|tarifa(?:\s+cobrada)?|pago|ped[áa]gio)\s*[:\-–]?\s*(?:r\$\s*)?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})""",
        RegexOption.IGNORE_CASE
    )
    private val moneyRegex = Regex("""(?:R\$\s*)?(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})""")

    private val knownConcessionaires = listOf(
        "CCR AutoBAn",
        "CCR NovaDutra",
        "CCR ViaOeste",
        "CCR RodoAnel",
        "CCR SPVias",
        "CCR ViaSul",
        "CCR ViaCosteira",
        "CCR RioSP",
        "CCR ViaLagos",
        "Ecovias",
        "Ecopistas",
        "Eco101",
        "Eco050",
        "Eco135",
        "EcoRioMinas",
        "Ecorodovias",
        "Rota das Bandeiras",
        "Renovias",
        "Autovias",
        "Centrovias",
        "Intervias",
        "ViaPaulista",
        "Arteris",
        "Triângulo do Sol",
        "TEBE",
        "Rodovias das Colinas",
        "SPMar",
        "Entrevias",
        "Cart",
        "Rodoanel Oeste",
        "Tamoios",
        "ViaRondon",
        "Eixo SP",
        "ViaBrasil",
        "Way-306",
        "Way-112"
    )

    fun parseRecognizedText(
        rawText: String,
        imageAccessed: Boolean = true,
        decodeCompleted: Boolean = true,
        ocrExecuted: Boolean = true,
        exception: Exception? = null
    ): TollTicketOcrResult {
        if (exception != null) {
            return TollTicketOcrResult(
                status = TollOcrStatus.FAILED,
                failureReason = TollOcrFailureReason.TECHNICAL_FAILURE,
                diagnosticMessage = TollOcrFailureReason.TECHNICAL_FAILURE.diagnosticMessage,
                imageAccessed = imageAccessed,
                decodeCompleted = decodeCompleted,
                ocrExecuted = ocrExecuted,
                textIdentified = false,
                fieldsNeedingReview = TollManualField.entries.toSet()
            )
        }

        if (!imageAccessed) {
            return TollTicketOcrResult(
                status = TollOcrStatus.FAILED,
                failureReason = TollOcrFailureReason.ACCESS_FAILED,
                diagnosticMessage = TollOcrFailureReason.ACCESS_FAILED.diagnosticMessage,
                imageAccessed = false,
                decodeCompleted = false,
                ocrExecuted = false,
                textIdentified = false,
                fieldsNeedingReview = TollManualField.entries.toSet()
            )
        }

        if (!decodeCompleted) {
            return TollTicketOcrResult(
                status = TollOcrStatus.FAILED,
                failureReason = TollOcrFailureReason.DECODE_FAILED,
                diagnosticMessage = TollOcrFailureReason.DECODE_FAILED.diagnosticMessage,
                imageAccessed = true,
                decodeCompleted = false,
                ocrExecuted = false,
                textIdentified = false,
                fieldsNeedingReview = TollManualField.entries.toSet()
            )
        }

        if (rawText.isBlank()) {
            return TollTicketOcrResult(
                status = TollOcrStatus.FAILED,
                failureReason = TollOcrFailureReason.NO_TEXT_RECOGNIZED,
                diagnosticMessage = TollOcrFailureReason.NO_TEXT_RECOGNIZED.diagnosticMessage,
                imageAccessed = true,
                decodeCompleted = true,
                ocrExecuted = ocrExecuted,
                textIdentified = false,
                recognizedLinesCount = 0,
                fieldsNeedingReview = TollManualField.entries.toSet()
            )
        }

        val lines = rawText
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .lines()
            .map { it.replace(Regex("""\s+"""), " ").trim() }
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) {
            return TollTicketOcrResult(
                status = TollOcrStatus.FAILED,
                failureReason = TollOcrFailureReason.NO_TEXT_RECOGNIZED,
                diagnosticMessage = TollOcrFailureReason.NO_TEXT_RECOGNIZED.diagnosticMessage,
                imageAccessed = true,
                decodeCompleted = true,
                ocrExecuted = ocrExecuted,
                textIdentified = false,
                recognizedLinesCount = 0,
                fieldsNeedingReview = TollManualField.entries.toSet()
            )
        }

        val dateResult = extractDate(lines)
        val timeResult = extractTime(lines)
        val highwayResult = extractHighway(lines)
        val concessionaireResult = extractConcessionaire(lines)
        val plazaResult = extractPlaza(lines, highwayResult, concessionaireResult)
        val amountResult = extractAmount(lines)
        val paymentHint = extractPaymentHint(lines)

        val reviewFields = mutableSetOf<TollManualField>()
        if (dateResult.isBlank()) reviewFields.add(TollManualField.DATE)
        if (timeResult.isBlank()) reviewFields.add(TollManualField.TIME)
        if (highwayResult.isBlank()) reviewFields.add(TollManualField.HIGHWAY)
        if (plazaResult.isBlank()) reviewFields.add(TollManualField.PLAZA)
        if (concessionaireResult.isBlank()) reviewFields.add(TollManualField.CONCESSIONAIRE)
        if (amountResult.isBlank()) reviewFields.add(TollManualField.AMOUNT)

        val identifiedCount = 6 - reviewFields.size
        val isLowLegibility = lines.size <= 2 && identifiedCount == 0

        val (status, failureReason, diagnosticMessage) = when {
            identifiedCount == 0 && isLowLegibility -> {
                Triple(
                    TollOcrStatus.FAILED,
                    TollOcrFailureReason.LOW_LEGIBILITY,
                    TollOcrFailureReason.LOW_LEGIBILITY.diagnosticMessage
                )
            }
            identifiedCount == 0 -> {
                Triple(
                    TollOcrStatus.FAILED,
                    TollOcrFailureReason.TEXT_WITHOUT_FIELDS,
                    TollOcrFailureReason.TEXT_WITHOUT_FIELDS.diagnosticMessage
                )
            }
            identifiedCount in 1..5 -> {
                Triple(
                    TollOcrStatus.NEEDS_REVIEW,
                    TollOcrFailureReason.PARTIAL_RECOGNITION,
                    TollOcrFailureReason.PARTIAL_RECOGNITION.diagnosticMessage
                )
            }
            else -> {
                Triple(
                    TollOcrStatus.COMPLETED,
                    null,
                    "Reconhecimento automático concluído com sucesso."
                )
            }
        }

        return TollTicketOcrResult(
            status = status,
            failureReason = failureReason,
            diagnosticMessage = diagnosticMessage,
            imageAccessed = true,
            decodeCompleted = true,
            ocrExecuted = ocrExecuted,
            textIdentified = true,
            recognizedLinesCount = lines.size,
            identifiedFieldsCount = identifiedCount,
            dateText = dateResult,
            timeText = timeResult,
            highway = highwayResult,
            plaza = plazaResult,
            concessionaire = concessionaireResult,
            amountText = amountResult,
            paymentMethodHint = paymentHint,
            fieldsNeedingReview = reviewFields
        )
    }

    private fun extractDate(lines: List<String>): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        lines.forEach { line ->
            val lower = normalizeText(line)
            val priority = when {
                lower.contains("data") || lower.contains("emissao") || lower.contains("passagem") -> 3
                lower.contains("valid") || lower.contains("venc") -> 0
                else -> 1
            }
            if (priority == 0) return@forEach
            dateRegex.findAll(line).forEach { match ->
                val formatted = normalizeDate(match.groupValues[1])
                if (formatted != null) {
                    candidates.add(priority to formatted)
                }
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractTime(lines: List<String>): String {
        val candidates = mutableListOf<Pair<Int, String>>()
        lines.forEach { line ->
            val lower = normalizeText(line)
            val priority = when {
                lower.contains("hora") || dateRegex.containsMatchIn(line) -> 3
                else -> 1
            }
            timeRegex.findAll(line).forEach { match ->
                val hh = match.groupValues[1].padStart(2, '0')
                val mm = match.groupValues[2].padStart(2, '0')
                candidates.add(priority to "$hh:$mm")
            }
        }
        return candidates.maxByOrNull { it.first }?.second.orEmpty()
    }

    private fun extractHighway(lines: List<String>): String {
        lines.forEach { line ->
            val hw = highwayRegex.find(line)
            if (hw != null) {
                return hw.groupValues[1]
                    .uppercase(Locale.ROOT)
                    .replace(Regex("""\s+"""), "-")
            }
        }
        lines.forEach { line ->
            val named = namedHighwayRegex.find(line)
            if (named != null) {
                val candidate = named.groupValues[1]
                    .replace(Regex("""\bkm\b.*$""", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (candidate.length >= 6) return candidate
            }
        }
        return ""
    }

    private fun extractConcessionaire(lines: List<String>): String {
        lines.forEach { line ->
            val exp = explicitConcRegex.find(line)
            if (exp != null) {
                val cleaned = cleanEntityName(exp.groupValues[1])
                if (cleaned.length >= 3) return cleaned
            }
        }

        lines.forEach { line ->
            val normLine = normalizeText(line)
            val matchedKnown = knownConcessionaires.firstOrNull { known ->
                normLine.contains(normalizeText(known))
            }
            if (matchedKnown != null) {
                val cleaned = cleanEntityName(line)
                return if (cleaned.length in 3..55 && !normalizeText(cleaned).contains("cnpj")) {
                    cleaned
                } else {
                    matchedKnown
                }
            }
        }

        lines.forEach { line ->
            val upper = line.uppercase(Locale.ROOT)
            if ((upper.contains(" S.A") || upper.contains(" S/A") || upper.contains(" LTDA") || upper.contains("CONCESSION")) &&
                !upper.contains("CNPJ") &&
                !upper.contains("CUPOM")
            ) {
                val cleaned = cleanEntityName(line)
                if (cleaned.length in 4..55) return cleaned
            }
        }
        return ""
    }

    private fun extractPlaza(
        lines: List<String>,
        highway: String,
        concessionaire: String
    ): String {
        lines.forEach { line ->
            val match = explicitPlazaRegex.find(line)
            if (match != null) {
                val cleaned = cleanPlazaName(match.groupValues[1], highway)
                if (cleaned.length >= 3) return cleaned
            }
        }

        lines.forEach { line ->
            val norm = normalizeText(line)
            if ((norm.contains("praca") || norm.contains("pedagio")) &&
                !norm.contains("valor") &&
                !norm.contains("recibo") &&
                !norm.contains("cupom") &&
                !norm.contains("fiscal") &&
                !norm.contains("cnpj")
            ) {
                val withoutLabel = line
                    .replace(Regex("""^(?:pra[çc]a(?:\s+de\s+ped[áa]gio)?|ped[áa]gio)\s*[:\-–]?\s*""", RegexOption.IGNORE_CASE), "")
                val cleaned = cleanPlazaName(withoutLabel, highway)
                if (cleaned.length >= 3 && !cleaned.equals(concessionaire, ignoreCase = true)) {
                    return cleaned
                }
            }
        }
        return ""
    }

    private fun extractAmount(lines: List<String>): String {
        val candidates = mutableListOf<Pair<Int, Double>>()
        lines.forEach { line ->
            val lower = normalizeText(line)
            if (lower.contains("troco") ||
                lower.contains("cnpj") ||
                lower.contains("cpf") ||
                lower.contains("coo") ||
                lower.contains("ccf") ||
                lower.contains("cep") ||
                lower.contains("km ")
            ) {
                return@forEach
            }

            val explicit = explicitAmountLineRegex.find(line)
            if (explicit != null) {
                parseBrAmount(explicit.groupValues[1])?.let { v ->
                    if (v in 0.5..500.0) candidates.add(10 to v)
                }
            }

            val priority = when {
                lower.contains("total") || lower.contains("valor") || lower.contains("tarifa") || lower.contains("pago") -> 8
                line.contains("R$", ignoreCase = true) -> 6
                lower.contains("debito") || lower.contains("credito") || lower.contains("dinheiro") || lower.contains("pix") -> 5
                else -> 1
            }

            moneyRegex.findAll(line).forEach { m ->
                parseBrAmount(m.groupValues[1])?.let { v ->
                    if (v in 0.5..500.0) candidates.add(priority to v)
                }
            }
        }

        val best = candidates.maxWithOrNull(compareBy<Pair<Int, Double>> { it.first }.thenBy { it.second })?.second
            ?: return ""
        return String.format(localeBr, "%.2f", best)
    }

    private fun extractPaymentHint(lines: List<String>): TollPaymentMethod? {
        val joined = normalizeText(lines.joinToString(" "))
        return when {
            joined.contains("pix") -> TollPaymentMethod.PIX
            joined.contains("debito") -> TollPaymentMethod.DEBIT_CARD
            joined.contains("credito") -> TollPaymentMethod.CREDIT_CARD
            joined.contains("dinheiro") || joined.contains("especie") -> TollPaymentMethod.DINHEIRO
            else -> null
        }
    }

    private fun cleanEntityName(raw: String): String {
        return raw
            .replace(Regex("""\bCNPJ\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('-', ':', '|', '/')
            .trim()
    }

    private fun cleanPlazaName(raw: String, highway: String): String {
        var cleaned = raw
            .replace(Regex("""\bkm\s*\d+(?:[.,+]\d+)?\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:r\$\s*)?\d{1,3}(?:\.\d{3})*,\d{2}\b"""), "")
            .replace(Regex("""\b\d+\s*eixos?\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bcat(?:egoria)?\.?\s*\d+\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(?:norte|sul|leste|oeste)\b""", RegexOption.IGNORE_CASE), "")
        if (highway.isNotBlank()) {
            cleaned = cleaned.replace(highway, "", ignoreCase = true)
        }
        return cleaned
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim('-', ':', '|', '/', ',')
            .trim()
    }

    private fun normalizeDate(raw: String): String? {
        val unified = raw.replace('-', '/')
        val parts = unified.split("/")
        if (parts.size != 3) return null
        val dd = parts[0].padStart(2, '0')
        val mm = parts[1].padStart(2, '0')
        val yyyy = if (parts[2].length == 2) "20${parts[2]}" else parts[2]
        val normalized = "$dd/$mm/$yyyy"
        val sdf = SimpleDateFormat("dd/MM/yyyy", localeBr).apply { isLenient = false }
        return if (runCatching { sdf.parse(normalized) }.getOrNull() != null) normalized else null
    }

    private fun parseBrAmount(raw: String): Double? {
        val cleaned = raw.trim()
        val normalized = if (cleaned.contains(",")) {
            cleaned.replace(".", "").replace(",", ".")
        } else {
            cleaned
        }
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    private fun normalizeText(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed.replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
    }
}

data class TollDuplicateConflict(
    val existingEntry: TollEntryEntity,
    val reason: String
)

object TollDuplicateDetector {

    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun findPotentialDuplicates(
        dateText: String,
        timeText: String,
        highway: String,
        plaza: String,
        concessionaire: String,
        amount: Double,
        existingEntries: List<TollEntryEntity>,
        excludeEntryId: Long? = null
    ): List<TollDuplicateConflict> {
        val normDate = VeloeTollParser.normalizeDateText(dateText)
        val normTimeMinutes = parseTimeMinutes(timeText) ?: return emptyList()
        val normHighway = normalizeHighwayCode(highway)
        val normPlaza = normalizePlace(plaza)
        val normConc = normalizeText(concessionaire)
        val targetCents = (amount * 100.0).roundToLong()

        val conflicts = mutableListOf<TollDuplicateConflict>()

        existingEntries.forEach { entry ->
            if (excludeEntryId != null && entry.id == excludeEntryId) return@forEach

            val entryDate = VeloeTollParser.normalizeDateText(entry.dateText)
            if (entryDate != normDate) return@forEach

            val entryTimeMinutes = parseTimeMinutes(entry.timeText) ?: return@forEach
            val minuteDiff = abs(normTimeMinutes - entryTimeMinutes)
            val entryCents = (entry.amount * 100.0).roundToLong()
            val sameAmount = abs(targetCents - entryCents) <= 1L

            val entryHighway = normalizeHighwayCode(entry.highway)
            val entryPlaza = normalizePlace(entry.plaza)
            val entryConc = normalizeText(entry.concessionaire)

            val sameHighway = normHighway.isNotBlank() && entryHighway.isNotBlank() && normHighway == entryHighway
            val samePlaza = normPlaza.isNotBlank() && entryPlaza.isNotBlank() &&
                (normPlaza == entryPlaza || normPlaza.contains(entryPlaza) || entryPlaza.contains(normPlaza))
            val distinctPlazasKnown = normPlaza.isNotBlank() && entryPlaza.isNotBlank() && !samePlaza
            val sameConc = normConc.isNotBlank() && entryConc.isNotBlank() &&
                (normConc == entryConc || normConc.contains(entryConc) || entryConc.contains(normConc))

            // Regra anti-falso-positivo: se ambas as praças foram informadas e são claramente diferentes,
            // ou horários estão distantes (> 15 min), não sinaliza duplicidade pelo mesmo valor.
            if (distinctPlazasKnown && minuteDiff > 2) return@forEach

            val originLabel = if (entry.entryOrigin == "MANUAL") {
                "lançamento manual"
            } else {
                "extrato ${entry.batchCode.ifBlank { "Veloe" }}"
            }

            when {
                // Mesma data + horário igual ou até 5 min + mesmo valor + alguma correspondência de local/concessionária
                minuteDiff <= 5 && sameAmount && (samePlaza || sameHighway || sameConc) -> {
                    conflicts.add(
                        TollDuplicateConflict(
                            existingEntry = entry,
                            reason = "Passagem equivalente já registrada ($originLabel) em ${entry.dateText} às ${entry.timeText}."
                        )
                    )
                }
                // Mesma praça explícita e mesmo valor dentro de 15 min
                samePlaza && minuteDiff <= 15 && sameAmount && (!sameHighway || normHighway == entryHighway) -> {
                    conflicts.add(
                        TollDuplicateConflict(
                            existingEntry = entry,
                            reason = "Passagem na mesma praça em horário próximo ($originLabel: ${entry.dateText} ${entry.timeText})."
                        )
                    )
                }
                // Mesma data + mesmo horário exato (<= 2 min) + mesma rodovia + mesma concessionária
                minuteDiff <= 2 && sameHighway && sameConc -> {
                    conflicts.add(
                        TollDuplicateConflict(
                            existingEntry = entry,
                            reason = "Já existe passagem registrada na mesma data, horário, rodovia e concessionária ($originLabel)."
                        )
                    )
                }
            }
        }

        return conflicts
    }

    private fun parseTimeMinutes(rawTime: String): Int? {
        val norm = VeloeTollParser.normalizeTimeText(rawTime)
        val parts = norm.split(":")
        if (parts.size < 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    private fun normalizeHighwayCode(raw: String): String {
        val clean = normalizeText(raw)
        if (clean.isBlank() || clean == "nao informada" || clean == "nao informado") return ""
        return clean.replace("-", "").replace(" ", "")
    }

    private fun normalizePlace(raw: String): String {
        val clean = normalizeText(raw)
        if (clean.isBlank() || clean == "nao informada" || clean == "nao informado") return ""
        return clean
    }

    private fun normalizeText(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(localeBr), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("""\p{InCombiningDiacriticalMarks}+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
