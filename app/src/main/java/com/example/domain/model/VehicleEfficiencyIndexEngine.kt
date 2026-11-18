package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FuelEntryEntity
import kotlin.math.abs
import kotlin.math.roundToInt

enum class EfficiencyClassification(val label: String) {
    IMPROVING("Consumo melhorando"),
    STABLE("Consumo estável"),
    WORSENING("Consumo piorando"),
    INSUFFICIENT_DATA("Dados insuficientes")
}

data class EfficiencyScoreBreakdown(
    val score: Int,
    val baseScore: Int = 70,
    val deltaContribution: Int,
    val stabilityContribution: Int,
    val trendContribution: Int,
    val formulaDescription: String
)

data class FuelEfficiencyEvaluation(
    val fuelName: String,
    val classification: EfficiencyClassification,
    val historicalAvgKmPerLiter: Double? = null,
    val recentAvgKmPerLiter: Double? = null,
    val evolutionDeltaPercent: Double? = null,
    val variationCoefficientPercent: Double? = null,
    val trendLabel: String = DiagnosticTrendType.INSUFFICIENT_DATA.label,
    val trendSummary: String = "",
    val validCyclesCount: Int = 0,
    val minimumCyclesRequired: Int = AutovexIntelligenceEngine.MIN_CYCLES_FOR_DIAGNOSTIC,
    val periodLabel: String = DiagnosticPeriodFilter.ALL.label,
    val isSampleReliable: Boolean = false,
    val scoreBreakdown: EfficiencyScoreBreakdown? = null,
    val explanation: String = "",
    val recommendation: String = "",
    val diagnosticSeverity: DiagnosticSeverity = DiagnosticSeverity.INSUFFICIENT_DATA
)

data class VehicleEfficiencyIndexReport(
    val selectedFuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val availableFuels: List<String> = emptyList(),
    val evaluationsByFuel: List<FuelEfficiencyEvaluation> = emptyList(),
    val excludedMixedCyclesCount: Int = 0,
    val openPartialEntriesCount: Int = 0,
    val methodologyNote: String =
        "Índice calculado exclusivamente sobre a evolução do rendimento (km/L) de cada combustível separadamente, sem misturar combustíveis, sem valores financeiros e sem diagnóstico mecânico."
)

/**
 * Motor determinístico e 100% offline do Índice de Eficiência do Veículo.
 *
 * Princípios invioláveis:
 * - Reutiliza integralmente AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(...) para evitar
 *   regras conflitantes ou duplicação de diagnóstico.
 * - Avalia exclusivamente eficiência de consumo (km/L), nunca afirma defeito mecânico.
 * - Mantém separação absoluta por combustível mesmo no filtro "Todos".
 * - Índice numérico (0–100) possui fórmula transparente e só é exibido com amostra >= 3 ciclos puros.
 */
object VehicleEfficiencyIndexEngine {

    private const val BASE_SCORE = 70.0

    fun evaluate(
        fuelEntries: List<FuelEntryEntity>,
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        nowMs: Long = System.currentTimeMillis()
    ): VehicleEfficiencyIndexReport {
        val diagReport = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = fuelEntries,
            fuelFilter = fuelFilter,
            periodFilter = periodFilter,
            nowMs = nowMs
        )

        val isAll = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)
        val sourceReports = if (isAll) {
            diagReport.perFuelReports
        } else {
            listOf(diagReport)
        }

        val evaluations = sourceReports.map { fuelDiag ->
            mapDiagnosticToEfficiency(fuelDiag)
        }

        return VehicleEfficiencyIndexReport(
            selectedFuelFilter = diagReport.selectedFuelFilter,
            availableFuels = diagReport.availableFuels,
            evaluationsByFuel = evaluations,
            excludedMixedCyclesCount = diagReport.excludedMixedCyclesCount,
            openPartialEntriesCount = diagReport.openPartialEntriesCount
        )
    }

    fun evaluateSingleFuel(
        fuelEntries: List<FuelEntryEntity>,
        fuelName: String,
        periodFilter: DiagnosticPeriodFilter = DiagnosticPeriodFilter.ALL,
        nowMs: Long = System.currentTimeMillis()
    ): FuelEfficiencyEvaluation {
        val diag = AutovexIntelligenceEngine.evaluateConsumptionDiagnostic(
            fuelEntries = fuelEntries,
            fuelFilter = fuelName,
            periodFilter = periodFilter,
            nowMs = nowMs
        )
        return mapDiagnosticToEfficiency(diag)
    }

    private fun mapDiagnosticToEfficiency(diag: ConsumptionDiagnosticReport): FuelEfficiencyEvaluation {
        val fuelName = diag.selectedFuelFilter
        val minRequired = diag.minimumCyclesRequired

        if (diag.analyzedCyclesCount < minRequired ||
            diag.historicalAvgKmPerLiter == null ||
            diag.recentAvgKmPerLiter == null ||
            diag.severity == DiagnosticSeverity.INSUFFICIENT_DATA
        ) {
            return FuelEfficiencyEvaluation(
                fuelName = fuelName,
                classification = EfficiencyClassification.INSUFFICIENT_DATA,
                historicalAvgKmPerLiter = diag.historicalAvgKmPerLiter,
                recentAvgKmPerLiter = diag.recentAvgKmPerLiter,
                evolutionDeltaPercent = diag.deltaPercent,
                variationCoefficientPercent = diag.variationCoefficientPercent,
                trendLabel = DiagnosticTrendType.INSUFFICIENT_DATA.label,
                trendSummary = diag.trendSummary.ifBlank {
                    "Necessário ao menos $minRequired ciclos fechados exclusivos de $fuelName."
                },
                validCyclesCount = diag.analyzedCyclesCount,
                minimumCyclesRequired = minRequired,
                periodLabel = diag.periodLabel,
                isSampleReliable = false,
                scoreBreakdown = null,
                explanation = "Amostra atual de $fuelName: ${diag.analyzedCyclesCount}/$minRequired ciclos completos exclusivos. Sem base estatística suficiente para classificar eficiência ou atribuir índice numérico.",
                recommendation = "Continue registrando abastecimentos completos (Tanque Cheio) com $fuelName para liberar o índice.",
                diagnosticSeverity = DiagnosticSeverity.INSUFFICIENT_DATA
            )
        }

        val deltaPct = diag.deltaPercent ?: 0.0
        val cvPct = diag.variationCoefficientPercent ?: 0.0

        val hasDropFinding = diag.findings.any {
            it.id == "diag_progressive_drop" ||
                it.id == "diag_sharp_drop" ||
                it.id == "diag_mild_drop"
        }
        val hasGainFinding = diag.findings.any {
            it.id == "diag_progressive_improvement" ||
                it.id == "diag_above_average" ||
                it.id == "diag_efficiency_gain"
        }

        val classification = when {
            diag.trendType == DiagnosticTrendType.PROGRESSIVE_DROP || hasDropFinding ->
                EfficiencyClassification.WORSENING
            diag.trendType == DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT ||
                diag.isPositiveTrend ||
                hasGainFinding ->
                EfficiencyClassification.IMPROVING
            else ->
                EfficiencyClassification.STABLE
        }

        // Fórmula transparente de 0 a 100 baseada exclusivamente na própria evolução em km/L e regularidade
        val deltaContribution = (deltaPct * 1.5).coerceIn(-25.0, 20.0)
        val stabilityContribution = ((10.0 - cvPct) * 0.5).coerceIn(-15.0, 10.0)
        val trendContribution = when (diag.trendType) {
            DiagnosticTrendType.PROGRESSIVE_IMPROVEMENT -> 5.0
            DiagnosticTrendType.PROGRESSIVE_DROP -> -5.0
            else -> 0.0
        }
        val rawScore = (BASE_SCORE + deltaContribution + stabilityContribution + trendContribution)
            .roundToInt()
            .coerceIn(0, 100)

        val deltaInt = deltaContribution.roundToInt()
        val stabilityInt = stabilityContribution.roundToInt()
        val trendInt = trendContribution.roundToInt()

        val breakdown = EfficiencyScoreBreakdown(
            score = rawScore,
            baseScore = BASE_SCORE.toInt(),
            deltaContribution = deltaInt,
            stabilityContribution = stabilityInt,
            trendContribution = trendInt,
            formulaDescription = "Base 70 + Evolução recente (${signedInt(deltaInt)}) + Regularidade CV (${signedInt(stabilityInt)}) + Tendência (${signedInt(trendInt)}) = $rawScore/100"
        )

        val explanation = buildExplanation(
            fuelName = fuelName,
            classification = classification,
            histKmL = diag.historicalAvgKmPerLiter,
            recentKmL = diag.recentAvgKmPerLiter,
            deltaPct = deltaPct,
            cvPct = cvPct,
            cyclesCount = diag.analyzedCyclesCount,
            periodLabel = diag.periodLabel
        )

        val recommendation = when (classification) {
            EfficiencyClassification.WORSENING ->
                "Acompanhe os próximos ciclos completos de $fuelName e consulte o Diagnóstico Inteligente de Consumo para detalhes da variação observada."
            EfficiencyClassification.IMPROVING ->
                "Rendimento recente de $fuelName superior à própria linha de base; mantenha o registro consistente em Tanque Cheio."
            EfficiencyClassification.STABLE ->
                "Padrão de consumo de $fuelName dentro da faixa histórica esperada, sem indício de perda contínua de eficiência."
            EfficiencyClassification.INSUFFICIENT_DATA -> ""
        }

        return FuelEfficiencyEvaluation(
            fuelName = fuelName,
            classification = classification,
            historicalAvgKmPerLiter = diag.historicalAvgKmPerLiter,
            recentAvgKmPerLiter = diag.recentAvgKmPerLiter,
            evolutionDeltaPercent = deltaPct,
            variationCoefficientPercent = cvPct,
            trendLabel = diag.trendType.label,
            trendSummary = diag.trendSummary,
            validCyclesCount = diag.analyzedCyclesCount,
            minimumCyclesRequired = minRequired,
            periodLabel = diag.periodLabel,
            isSampleReliable = true,
            scoreBreakdown = breakdown,
            explanation = explanation,
            recommendation = recommendation,
            diagnosticSeverity = diag.severity
        )
    }

    private fun buildExplanation(
        fuelName: String,
        classification: EfficiencyClassification,
        histKmL: Double,
        recentKmL: Double,
        deltaPct: Double,
        cvPct: Double,
        cyclesCount: Int,
        periodLabel: String
    ): String {
        val absDelta = Formatters.formatNumber(abs(deltaPct), 1)
        val recentStr = "${Formatters.formatNumber(recentKmL, 2)} km/L"
        val histStr = "${Formatters.formatNumber(histKmL, 2)} km/L"
        val cvStr = "${Formatters.formatNumber(cvPct, 1)}%"

        return when (classification) {
            EfficiencyClassification.IMPROVING ->
                "Em $cyclesCount ciclo(s) completo(s) de $fuelName ($periodLabel), o consumo recente ($recentStr) avançou +$absDelta% frente à média histórica ($histStr), com dispersão CV de $cvStr."
            EfficiencyClassification.WORSENING ->
                "Em $cyclesCount ciclo(s) completo(s) de $fuelName ($periodLabel), o consumo recente ($recentStr) recuou -$absDelta% frente à referência anterior ($histStr). Alterações no rendimento podem refletir trajeto, clima, tráfego ou qualidade do combustível, sem afirmar defeito mecânico."
            EfficiencyClassification.STABLE ->
                "Em $cyclesCount ciclo(s) completo(s) de $fuelName ($periodLabel), o rendimento recente ($recentStr) permanece alinhado à média histórica ($histStr), com variação de ${Formatters.formatSignedPercent(deltaPct)} e CV de $cvStr."
            EfficiencyClassification.INSUFFICIENT_DATA -> ""
        }
    }

    private fun signedInt(value: Int): String = if (value >= 0) "+$value" else "$value"
}
