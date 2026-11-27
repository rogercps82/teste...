package com.example.domain.model

import com.example.core.util.Formatters
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class ComparisonWindowMode(val shortLabel: String) {
    MONTH_TO_DATE("Mês Equivalente"),
    ROLLING_30_DAYS("30d vs 30d")
}

enum class IntelligenceFuelScope {
    ALL_FUELS,
    ACTIVE_FUEL_ONLY
}

enum class SpendProjectionStatus {
    AVAILABLE,
    NO_DATA_THIS_MONTH,
    INSUFFICIENT_SAMPLE
}

data class SpendEvolutionPoint(
    val label: String,
    val cumulativeAmount: Double,
    val detail: String,
    val isProjected: Boolean = false
)

data class MonthlySpendProjection(
    val status: SpendProjectionStatus = SpendProjectionStatus.NO_DATA_THIS_MONTH,
    val monthLabel: String = "",
    val spentSoFar: Double = 0.0,
    val projectedMonthTotal: Double? = null,
    val remainingEstimated: Double? = null,
    val dailyAverageRate: Double? = null,
    val refuelCountInMonth: Int = 0,
    val daysElapsed: Int = 1,
    val daysInMonth: Int = 30,
    val daysRemaining: Int = 29,
    val elapsedProgressFraction: Float = 0f,
    val spendToProjectedFraction: Float = 0f,
    val fuelScopeLabel: String = "Todos os combustíveis",
    val methodologyDisclaimer: String = "",
    val evolutionPoints: List<SpendEvolutionPoint> = emptyList()
)

enum class EfficiencyTrendStatus(val displayLabel: String) {
    IMPROVING("Melhora na eficiência"),
    STABLE("Estabilidade do consumo"),
    WORSENING("Aumento do consumo"),
    INSUFFICIENT_DATA("Ausência de dados suficientes")
}

data class EfficiencyCyclePoint(
    val label: String,
    val kmPerLiter: Double,
    val distanceKm: Double,
    val liters: Double,
    val timestampMs: Long,
    val fuelFamily: String
)

data class EfficiencyTrendInsight(
    val status: EfficiencyTrendStatus = EfficiencyTrendStatus.INSUFFICIENT_DATA,
    val fuelFamilyLabel: String = "Sem base homogênea",
    val recentAvgKmL: Double? = null,
    val baselineAvgKmL: Double? = null,
    val deltaPercent: Double? = null,
    val totalHomogeneousCycles: Int = 0,
    val recentCyclesCount: Int = 0,
    val baselineCyclesCount: Int = 0,
    val totalDistanceAnalyzedKm: Double = 0.0,
    val explanation: String = "Registre ao menos 3 ciclos fechados (tanque cheio) do mesmo combustível para avaliar a tendência real de eficiência.",
    val cyclePoints: List<EfficiencyCyclePoint> = emptyList()
)

data class PeriodMetricsSummary(
    val label: String = "",
    val fuelSpent: Double? = null,
    val liters: Double? = null,
    val kmDriven: Double? = null,
    val avgKmPerLiter: Double? = null,
    val refuelCount: Int = 0,
    val tripCount: Int = 0
)

data class EquivalentPeriodComparison(
    val mode: ComparisonWindowMode = ComparisonWindowMode.MONTH_TO_DATE,
    val durationDays: Int = 1,
    val currentPeriod: PeriodMetricsSummary = PeriodMetricsSummary(),
    val previousPeriod: PeriodMetricsSummary = PeriodMetricsSummary(),
    val hasComparableData: Boolean = false,
    val fuelScopeLabel: String = "Todos os combustíveis",
    val methodologyNote: String = ""
)

enum class CalendarDayActivityType {
    NONE,
    TRIP_ONLY,
    REFUEL_ONLY,
    BOTH
}

data class CalendarDayRecord(
    val timestampMs: Long,
    val timeLabel: String,
    val category: String,
    val title: String,
    val valueText: String,
    val subtitle: String = ""
)

data class CalendarDayCell(
    val dayOfMonth: Int,
    val dateMillis: Long,
    val dateLabel: String,
    val isToday: Boolean,
    val isFuture: Boolean,
    val refuelCount: Int,
    val fuelSpent: Double,
    val fuelLiters: Double,
    val tripCount: Int,
    val tripKm: Double,
    val activityType: CalendarDayActivityType,
    val intensityFraction: Float,
    val records: List<CalendarDayRecord>
)

data class MonthlyUsageCalendar(
    val year: Int = 2026,
    val monthNumber: Int = 1,
    val monthTitle: String = "",
    val firstDayOfWeekColumn: Int = 0, // 0 = Domingo .. 6 = Sábado
    val daysInMonth: Int = 30,
    val todayDayOfMonth: Int = 1,
    val activeDaysCount: Int = 0,
    val refuelDaysCount: Int = 0,
    val tripDaysCount: Int = 0,
    val totalMonthFuelSpent: Double = 0.0,
    val totalMonthTripKm: Double = 0.0,
    val days: List<CalendarDayCell> = emptyList()
)

enum class VariationAlertType {
    SPEND_ABOVE_HISTORICAL,
    CONSUMPTION_SHIFT,
    DISTANCE_VARIATION,
    REFUEL_FREQUENCY_SHIFT
}

enum class VariationSeverity {
    ATTENTION,
    INFO
}

data class UnusualVariationAlert(
    val id: String,
    val type: VariationAlertType,
    val severity: VariationSeverity,
    val headline: String,
    val summary: String,
    val deltaBadge: String,
    val justificationDetails: List<String>
)

data class UnusualVariationReport(
    val hasSufficientHistory: Boolean = false,
    val statusMessage: String = "Histórico insuficiente para análise",
    val alerts: List<UnusualVariationAlert> = emptyList(),
    val analyzedChecksCount: Int = 0
)

data class CockpitIntelligenceSnapshot(
    val fuelScope: IntelligenceFuelScope = IntelligenceFuelScope.ALL_FUELS,
    val activeFuelCategory: String? = null,
    val comparisonMode: ComparisonWindowMode = ComparisonWindowMode.MONTH_TO_DATE,
    val spendProjection: MonthlySpendProjection = MonthlySpendProjection(),
    val efficiencyTrend: EfficiencyTrendInsight = EfficiencyTrendInsight(),
    val periodComparison: EquivalentPeriodComparison = EquivalentPeriodComparison(),
    val usageCalendar: MonthlyUsageCalendar = MonthlyUsageCalendar(),
    val unusualVariations: UnusualVariationReport = UnusualVariationReport()
)

/**
 * Motor determinístico do módulo Intelligence Analytics do Cockpit AUTOVEX 2.0.
 *
 * Princípios obrigatórios:
 * - Opera 100% sobre registros reais do Room (abastecimentos e deslocamentos).
 * - Nunca fabrica dados, metas artificiais ou diagnósticos mecânicos.
 * - Comparativos sempre utilizam janelas de duração equivalente.
 * - Tendência de eficiência usa exclusivamente ciclos fechados homogêneos (mesma família de combustível).
 * - Projetado para rodar fora da main thread (`Dispatchers.Default`).
 */
object CockpitIntelligenceAnalytics {

    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val MIN_DAYS_FOR_SINGLE_REFUEL_PROJECTION = 5
    private const val EFFICIENCY_TREND_THRESHOLD_PCT = 3.0
    private const val SPEND_SPIKE_THRESHOLD_PCT = 35.0
    private const val CONSUMPTION_DROP_THRESHOLD_PCT = -12.0
    private const val CONSUMPTION_GAIN_THRESHOLD_PCT = 15.0
    private const val DISTANCE_SHIFT_THRESHOLD_PCT = 35.0
    private const val REFUEL_INTERVAL_SHIFT_THRESHOLD_PCT = 40.0

    private val ptBrLocale = Locale("pt", "BR")

    fun normalizeFuelCategory(fuelType: String?): String? {
        val norm = fuelType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            norm.isEmpty() || norm.contains("misto") -> null
            norm.contains("etanol") || norm.contains("álcool") || norm.contains("alcool") -> "Etanol"
            norm.contains("gasolina") -> "Gasolina"
            norm.contains("diesel") -> "Diesel"
            norm.contains("gnv") || norm.contains("gás") || norm.contains("gas natural") -> "GNV"
            else -> null
        }
    }

    fun buildSnapshot(
        fuelEntries: List<FuelEntryEntity>,
        tripEntries: List<TripEntryEntity> = emptyList(),
        activeFuelType: String? = null,
        fuelScope: IntelligenceFuelScope = IntelligenceFuelScope.ALL_FUELS,
        comparisonMode: ComparisonWindowMode = ComparisonWindowMode.MONTH_TO_DATE,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): CockpitIntelligenceSnapshot {
        val normalizedActiveFuel = normalizeFuelCategory(activeFuelType)
        val effectiveFuelFilter = if (fuelScope == IntelligenceFuelScope.ACTIVE_FUEL_ONLY) {
            normalizedActiveFuel
        } else {
            null
        }
        val fuelScopeLabel = effectiveFuelFilter?.let { "Filtro: $it" } ?: "Todos os combustíveis"

        val validFuelEntries = fuelEntries
            .filter { it.timestamp > 0L && it.totalPrice.isFinite() && it.liters.isFinite() && it.odometer.isFinite() }
            .sortedWith(compareBy<FuelEntryEntity>({ it.timestamp }, { it.odometer }, { it.id }))

        val scopedFuelEntries = if (effectiveFuelFilter != null) {
            validFuelEntries.filter { normalizeFuelCategory(it.fuelType) == effectiveFuelFilter }
        } else {
            validFuelEntries
        }

        val validTrips = tripEntries
            .filter { it.startTimestamp > 0L && it.startOdometer.isFinite() }
            .sortedBy { it.startTimestamp }

        // Ciclos fechados sempre calculados sobre a linha contínua real do tanque para não corromper odômetro,
        // filtrando depois estritamente por homogeneidade da família de combustível.
        val fullCyclesAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(validFuelEntries)
        val homogeneousCycles = fullCyclesAnalysis.completedCycles.mapNotNull { cycle ->
            resolveHomogeneousCycleFamily(cycle)?.let { family -> cycle to family }
        }

        val spendProjection = computeMonthlySpendProjection(
            scopedFuelEntries = scopedFuelEntries,
            fuelScopeLabel = fuelScopeLabel,
            nowMs = nowMs,
            timeZone = timeZone
        )

        val efficiencyTrend = computeEfficiencyTrend(
            homogeneousCycles = homogeneousCycles,
            preferredFuelFamily = effectiveFuelFilter ?: normalizedActiveFuel,
            strictFuelFilter = effectiveFuelFilter != null,
            timeZone = timeZone
        )

        val periodComparison = computeEquivalentPeriodComparison(
            scopedFuelEntries = scopedFuelEntries,
            validTrips = validTrips,
            homogeneousCycles = homogeneousCycles,
            effectiveFuelFilter = effectiveFuelFilter,
            fuelScopeLabel = fuelScopeLabel,
            mode = comparisonMode,
            nowMs = nowMs,
            timeZone = timeZone
        )

        val usageCalendar = computeMonthlyUsageCalendar(
            scopedFuelEntries = scopedFuelEntries,
            validTrips = validTrips,
            nowMs = nowMs,
            timeZone = timeZone
        )

        val unusualVariations = computeUnusualVariations(
            scopedFuelEntries = scopedFuelEntries,
            homogeneousCycles = homogeneousCycles,
            preferredFuelFamily = effectiveFuelFilter ?: normalizedActiveFuel,
            spendProjection = spendProjection,
            periodComparison = periodComparison,
            nowMs = nowMs,
            timeZone = timeZone
        )

        return CockpitIntelligenceSnapshot(
            fuelScope = if (effectiveFuelFilter != null) IntelligenceFuelScope.ACTIVE_FUEL_ONLY else IntelligenceFuelScope.ALL_FUELS,
            activeFuelCategory = normalizedActiveFuel,
            comparisonMode = comparisonMode,
            spendProjection = spendProjection,
            efficiencyTrend = efficiencyTrend,
            periodComparison = periodComparison,
            usageCalendar = usageCalendar,
            unusualVariations = unusualVariations
        )
    }

    private fun resolveHomogeneousCycleFamily(cycle: FuelConsumptionCycle): String? {
        val entriesInCycle = listOf(cycle.startEntry, cycle.endEntry) + cycle.partialEntries
        val families = entriesInCycle.mapNotNull { normalizeFuelCategory(it.fuelType) }.distinct()
        return if (families.size == 1 && entriesInCycle.all { normalizeFuelCategory(it.fuelType) == families.first() }) {
            families.first()
        } else {
            null
        }
    }

    private fun computeMonthlySpendProjection(
        scopedFuelEntries: List<FuelEntryEntity>,
        fuelScopeLabel: String,
        nowMs: Long,
        timeZone: TimeZone
    ): MonthlySpendProjection {
        val nowCal = calendarAt(nowMs, timeZone)
        val year = nowCal.get(Calendar.YEAR)
        val month = nowCal.get(Calendar.MONTH)
        val daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val daysElapsed = nowCal.get(Calendar.DAY_OF_MONTH).coerceIn(1, daysInMonth)
        val daysRemaining = (daysInMonth - daysElapsed).coerceAtLeast(0)

        val monthStartMs = startOfMonthMs(year, month, timeZone)
        val monthLabel = formatMonthTitle(year, month, timeZone)

        val monthEntries = scopedFuelEntries
            .filter { it.timestamp in monthStartMs..nowMs && it.totalPrice > 0.0 }
            .sortedBy { it.timestamp }

        val spentSoFar = FuelCalculationUtils.roundDecimal(monthEntries.sumOf { it.totalPrice }, 2)
        val refuelCount = monthEntries.size
        val elapsedFraction = (daysElapsed.toFloat() / daysInMonth.toFloat()).coerceIn(0f, 1f)

        if (refuelCount == 0 || spentSoFar <= 0.0) {
            return MonthlySpendProjection(
                status = SpendProjectionStatus.NO_DATA_THIS_MONTH,
                monthLabel = monthLabel,
                spentSoFar = 0.0,
                projectedMonthTotal = null,
                remainingEstimated = null,
                dailyAverageRate = null,
                refuelCountInMonth = 0,
                daysElapsed = daysElapsed,
                daysInMonth = daysInMonth,
                daysRemaining = daysRemaining,
                elapsedProgressFraction = elapsedFraction,
                spendToProjectedFraction = 0f,
                fuelScopeLabel = fuelScopeLabel,
                methodologyDisclaimer = "Nenhum abastecimento registrado em $monthLabel ($fuelScopeLabel). A projeção mensal será calculada automaticamente a partir dos lançamentos reais do mês."
            )
        }

        if (refuelCount == 1 && daysElapsed < MIN_DAYS_FOR_SINGLE_REFUEL_PROJECTION) {
            return MonthlySpendProjection(
                status = SpendProjectionStatus.INSUFFICIENT_SAMPLE,
                monthLabel = monthLabel,
                spentSoFar = spentSoFar,
                projectedMonthTotal = null,
                remainingEstimated = null,
                dailyAverageRate = null,
                refuelCountInMonth = refuelCount,
                daysElapsed = daysElapsed,
                daysInMonth = daysInMonth,
                daysRemaining = daysRemaining,
                elapsedProgressFraction = elapsedFraction,
                spendToProjectedFraction = 0f,
                fuelScopeLabel = fuelScopeLabel,
                methodologyDisclaimer = "Amostra inicial muito curta ($daysElapsed dia(s) decorrido(s) e apenas 1 abastecimento). Para evitar distorções no início do mês, aguarde pelo menos 5 dias ou um segundo abastecimento para projetar o fechamento."
            )
        }

        val dailyRate = spentSoFar / daysElapsed.toDouble()
        val projectedTotal = FuelCalculationUtils.roundDecimal(dailyRate * daysInMonth.toDouble(), 2)
        val remainingEstimated = FuelCalculationUtils.roundDecimal((projectedTotal - spentSoFar).coerceAtLeast(0.0), 2)
        val spendFraction = if (projectedTotal > 0.0) {
            (spentSoFar / projectedTotal).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

        val evolutionPoints = buildSpendEvolutionSeries(
            monthEntries = monthEntries,
            daysElapsed = daysElapsed,
            daysInMonth = daysInMonth,
            spentSoFar = spentSoFar,
            projectedTotal = projectedTotal,
            timeZone = timeZone
        )

        val disclaimer = if (daysRemaining == 0) {
            "Fechamento do mês ($daysElapsed/$daysInMonth dias) com $refuelCount abastecimento(s) real(is). Ritmo médio: ${Formatters.formatCurrency(dailyRate)}/dia."
        } else {
            "Estimativa linear baseada em $refuelCount abastecimento(s) nos $daysElapsed primeiros dias do mês (${Formatters.formatCurrency(dailyRate)}/dia × $daysInMonth dias). Valor estimado, não definitivo."
        }

        return MonthlySpendProjection(
            status = SpendProjectionStatus.AVAILABLE,
            monthLabel = monthLabel,
            spentSoFar = spentSoFar,
            projectedMonthTotal = projectedTotal,
            remainingEstimated = remainingEstimated,
            dailyAverageRate = FuelCalculationUtils.roundDecimal(dailyRate, 2),
            refuelCountInMonth = refuelCount,
            daysElapsed = daysElapsed,
            daysInMonth = daysInMonth,
            daysRemaining = daysRemaining,
            elapsedProgressFraction = elapsedFraction,
            spendToProjectedFraction = spendFraction,
            fuelScopeLabel = fuelScopeLabel,
            methodologyDisclaimer = disclaimer,
            evolutionPoints = evolutionPoints
        )
    }

    private fun buildSpendEvolutionSeries(
        monthEntries: List<FuelEntryEntity>,
        daysElapsed: Int,
        daysInMonth: Int,
        spentSoFar: Double,
        projectedTotal: Double,
        timeZone: TimeZone
    ): List<SpendEvolutionPoint> {
        val byDay = sortedMapOf<Int, Double>()
        for (entry in monthEntries) {
            val day = calendarAt(entry.timestamp, timeZone).get(Calendar.DAY_OF_MONTH)
            byDay[day] = (byDay[day] ?: 0.0) + entry.totalPrice
        }

        val points = mutableListOf<SpendEvolutionPoint>()
        var runningTotal = 0.0
        if (!byDay.containsKey(1)) {
            points.add(
                SpendEvolutionPoint(
                    label = "D01",
                    cumulativeAmount = 0.0,
                    detail = "Início do mês",
                    isProjected = false
                )
            )
        }
        for ((day, daySpend) in byDay) {
            runningTotal = FuelCalculationUtils.roundDecimal(runningTotal + daySpend, 2)
            points.add(
                SpendEvolutionPoint(
                    label = "D%02d".format(day),
                    cumulativeAmount = runningTotal,
                    detail = "Acumulado real no dia $day (+${Formatters.formatCurrency(daySpend)})",
                    isProjected = false
                )
            )
        }
        if (byDay.lastKey() < daysElapsed) {
            points.add(
                SpendEvolutionPoint(
                    label = "D%02d".format(daysElapsed),
                    cumulativeAmount = spentSoFar,
                    detail = "Acumulado real até hoje (dia $daysElapsed)",
                    isProjected = false
                )
            )
        }
        if (daysElapsed < daysInMonth) {
            points.add(
                SpendEvolutionPoint(
                    label = "Proj D$daysInMonth",
                    cumulativeAmount = projectedTotal,
                    detail = "Projeção estimada para o fechamento do mês",
                    isProjected = true
                )
            )
        }
        return points
    }

    private fun computeEfficiencyTrend(
        homogeneousCycles: List<Pair<FuelConsumptionCycle, String>>,
        preferredFuelFamily: String?,
        strictFuelFilter: Boolean,
        timeZone: TimeZone
    ): EfficiencyTrendInsight {
        if (homogeneousCycles.isEmpty()) {
            return EfficiencyTrendInsight(
                status = EfficiencyTrendStatus.INSUFFICIENT_DATA,
                fuelFamilyLabel = preferredFuelFamily ?: "Sem ciclos homogêneos",
                explanation = "Nenhum ciclo fechado (tanque cheio) de combustível homogêneo disponível. Complete o tanque para gerar médias reais de consumo (km/L)."
            )
        }

        val targetFamily = when {
            strictFuelFilter && preferredFuelFamily != null -> preferredFuelFamily
            preferredFuelFamily != null && homogeneousCycles.any { it.second == preferredFuelFamily } -> preferredFuelFamily
            else -> homogeneousCycles.last().second
        }

        val familyCycles = homogeneousCycles
            .filter { it.second == targetFamily }
            .map { it.first }

        val dateFmt = SimpleDateFormat("dd/MM", ptBrLocale).apply { this.timeZone = timeZone }
        val cyclePoints = familyCycles.takeLast(8).map { cycle ->
            EfficiencyCyclePoint(
                label = dateFmt.format(Date(cycle.endEntry.timestamp)),
                kmPerLiter = FuelCalculationUtils.roundDecimal(cycle.kmPerLiter, 2),
                distanceKm = FuelCalculationUtils.roundDecimal(cycle.distanceKm, 1),
                liters = FuelCalculationUtils.roundDecimal(cycle.totalLiters, 2),
                timestampMs = cycle.endEntry.timestamp,
                fuelFamily = targetFamily
            )
        }

        val totalDistance = FuelCalculationUtils.roundDecimal(familyCycles.sumOf { it.distanceKm }, 1)

        if (familyCycles.size < 3) {
            val singleAvg = familyCycles
                .takeIf { it.isNotEmpty() }
                ?.let { list ->
                    val dist = list.sumOf { it.distanceKm }
                    val lit = list.sumOf { it.totalLiters }
                    if (lit > 0.0) FuelCalculationUtils.roundDecimal(dist / lit, 2) else null
                }
            return EfficiencyTrendInsight(
                status = EfficiencyTrendStatus.INSUFFICIENT_DATA,
                fuelFamilyLabel = "Base homogênea: $targetFamily",
                recentAvgKmL = singleAvg,
                baselineAvgKmL = null,
                deltaPercent = null,
                totalHomogeneousCycles = familyCycles.size,
                recentCyclesCount = familyCycles.size,
                baselineCyclesCount = 0,
                totalDistanceAnalyzedKm = totalDistance,
                explanation = "Existem ${familyCycles.size} ciclo(s) fechado(s) de $targetFamily. São necessários ao menos 3 ciclos fechados do mesmo combustível para identificar tendência sem misturar combustíveis.",
                cyclePoints = cyclePoints
            )
        }

        // Compara janela recente (1..3 últimos ciclos) contra os ciclos anteriores da mesma família
        val recentCount = min(3, max(1, familyCycles.size / 2))
        val baselineCycles = familyCycles.dropLast(recentCount)
        val recentCycles = familyCycles.takeLast(recentCount)

        val recentDist = recentCycles.sumOf { it.distanceKm }
        val recentLiters = recentCycles.sumOf { it.totalLiters }
        val baseDist = baselineCycles.sumOf { it.distanceKm }
        val baseLiters = baselineCycles.sumOf { it.totalLiters }

        if (recentLiters <= 0.0 || baseLiters <= 0.0 || baseDist <= 0.0) {
            return EfficiencyTrendInsight(
                status = EfficiencyTrendStatus.INSUFFICIENT_DATA,
                fuelFamilyLabel = "Base homogênea: $targetFamily",
                totalHomogeneousCycles = familyCycles.size,
                cyclePoints = cyclePoints
            )
        }

        val recentKmL = recentDist / recentLiters
        val baselineKmL = baseDist / baseLiters
        val deltaPct = ((recentKmL - baselineKmL) / baselineKmL) * 100.0

        val status = when {
            deltaPct >= EFFICIENCY_TREND_THRESHOLD_PCT -> EfficiencyTrendStatus.IMPROVING
            deltaPct <= -EFFICIENCY_TREND_THRESHOLD_PCT -> EfficiencyTrendStatus.WORSENING
            else -> EfficiencyTrendStatus.STABLE
        }

        val recentFmt = Formatters.formatNumber(recentKmL, 2)
        val baseFmt = Formatters.formatNumber(baselineKmL, 2)
        val pctSigned = "${if (deltaPct >= 0.0) "+" else ""}${Formatters.formatNumber(deltaPct, 1)}%"

        val explanation = when (status) {
            EfficiencyTrendStatus.IMPROVING ->
                "Últimos $recentCount ciclo(s) de $targetFamily com média ponderada de $recentFmt km/L contra $baseFmt km/L na base anterior ($pctSigned)."
            EfficiencyTrendStatus.WORSENING ->
                "Últimos $recentCount ciclo(s) de $targetFamily renderam $recentFmt km/L frente a $baseFmt km/L na base anterior ($pctSigned), indicando maior consumo de combustível."
            EfficiencyTrendStatus.STABLE ->
                "Consumo recente de $recentFmt km/L mantém-se estável em relação à base de $baseFmt km/L ($pctSigned) em ciclos fechados de $targetFamily."
            EfficiencyTrendStatus.INSUFFICIENT_DATA -> ""
        }

        return EfficiencyTrendInsight(
            status = status,
            fuelFamilyLabel = "Base homogênea: $targetFamily",
            recentAvgKmL = FuelCalculationUtils.roundDecimal(recentKmL, 2),
            baselineAvgKmL = FuelCalculationUtils.roundDecimal(baselineKmL, 2),
            deltaPercent = FuelCalculationUtils.roundDecimal(deltaPct, 1),
            totalHomogeneousCycles = familyCycles.size,
            recentCyclesCount = recentCount,
            baselineCyclesCount = baselineCycles.size,
            totalDistanceAnalyzedKm = totalDistance,
            explanation = explanation,
            cyclePoints = cyclePoints
        )
    }

    private fun computeEquivalentPeriodComparison(
        scopedFuelEntries: List<FuelEntryEntity>,
        validTrips: List<TripEntryEntity>,
        homogeneousCycles: List<Pair<FuelConsumptionCycle, String>>,
        effectiveFuelFilter: String?,
        fuelScopeLabel: String,
        mode: ComparisonWindowMode,
        nowMs: Long,
        timeZone: TimeZone
    ): EquivalentPeriodComparison {
        val nowCal = calendarAt(nowMs, timeZone)
        val currentStartMs: Long
        val currentEndMs: Long
        val prevStartMs: Long
        val prevEndMs: Long
        val durationDays: Int
        val currentLabel: String
        val prevLabel: String

        if (mode == ComparisonWindowMode.MONTH_TO_DATE) {
            val curYear = nowCal.get(Calendar.YEAR)
            val curMonth = nowCal.get(Calendar.MONTH)
            val curDay = nowCal.get(Calendar.DAY_OF_MONTH)

            val prevCal = Calendar.getInstance(timeZone).apply {
                set(Calendar.YEAR, curYear)
                set(Calendar.MONTH, curMonth)
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -1)
            }
            val prevYear = prevCal.get(Calendar.YEAR)
            val prevMonth = prevCal.get(Calendar.MONTH)
            val prevMonthMaxDay = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            // Normalização rigorosa: compara exatamente a mesma quantidade de dias em ambos os meses
            durationDays = min(curDay, prevMonthMaxDay).coerceAtLeast(1)

            currentStartMs = startOfMonthMs(curYear, curMonth, timeZone)
            currentEndMs = min(nowMs, endOfDayMs(curYear, curMonth, durationDays, timeZone))

            prevStartMs = startOfMonthMs(prevYear, prevMonth, timeZone)
            prevEndMs = endOfDayMs(prevYear, prevMonth, durationDays, timeZone)

            val curShortMonth = formatMonthShort(curYear, curMonth, timeZone)
            val prevShortMonth = formatMonthShort(prevYear, prevMonth, timeZone)
            currentLabel = "$curShortMonth (D1–D$durationDays)"
            prevLabel = "$prevShortMonth (D1–D$durationDays)"
        } else {
            durationDays = 30
            currentEndMs = nowMs
            currentStartMs = nowMs - (30L * DAY_MS)
            prevEndMs = currentStartMs - 1L
            prevStartMs = currentStartMs - (30L * DAY_MS)
            currentLabel = "Últimos 30 dias"
            prevLabel = "30 dias anteriores"
        }

        val filteredCycles = if (effectiveFuelFilter != null) {
            homogeneousCycles.filter { it.second == effectiveFuelFilter }
        } else {
            homogeneousCycles
        }

        // Verifica se existe histórico suficiente no período anterior para não distorcer comparativo
        val earliestFuelMs = scopedFuelEntries.firstOrNull()?.timestamp
        val earliestTripMs = validTrips.firstOrNull()?.startTimestamp
        val hasPriorFuelCoverage = earliestFuelMs != null && earliestFuelMs <= prevEndMs
        val hasPriorTripCoverage = earliestTripMs != null && earliestTripMs <= prevEndMs

        val curSummary = summarizePeriod(
            label = currentLabel,
            startMs = currentStartMs,
            endMs = currentEndMs,
            scopedFuelEntries = scopedFuelEntries,
            validTrips = validTrips,
            homogeneousCycles = filteredCycles,
            hasCoverageForZero = true
        )
        val prevSummary = summarizePeriod(
            label = prevLabel,
            startMs = prevStartMs,
            endMs = prevEndMs,
            scopedFuelEntries = scopedFuelEntries,
            validTrips = validTrips,
            homogeneousCycles = filteredCycles,
            hasCoverageForZero = hasPriorFuelCoverage || hasPriorTripCoverage
        )

        val hasComparableData = (curSummary.fuelSpent != null && prevSummary.fuelSpent != null) ||
            (curSummary.kmDriven != null && prevSummary.kmDriven != null) ||
            (curSummary.avgKmPerLiter != null && prevSummary.avgKmPerLiter != null)

        val note = if (hasComparableData) {
            "Comparação normalizada em janelas idênticas de $durationDays dia(s) ($fuelScopeLabel)."
        } else {
            "Ainda não há registros em ambos os períodos equivalentes de $durationDays dia(s) para calcular variações percentuais válidas."
        }

        return EquivalentPeriodComparison(
            mode = mode,
            durationDays = durationDays,
            currentPeriod = curSummary,
            previousPeriod = prevSummary,
            hasComparableData = hasComparableData,
            fuelScopeLabel = fuelScopeLabel,
            methodologyNote = note
        )
    }

    private fun summarizePeriod(
        label: String,
        startMs: Long,
        endMs: Long,
        scopedFuelEntries: List<FuelEntryEntity>,
        validTrips: List<TripEntryEntity>,
        homogeneousCycles: List<Pair<FuelConsumptionCycle, String>>,
        hasCoverageForZero: Boolean
    ): PeriodMetricsSummary {
        val periodFuel = scopedFuelEntries.filter { it.timestamp in startMs..endMs }
        val periodTrips = validTrips.filter { it.startTimestamp in startMs..endMs }

        val fuelSpent = when {
            periodFuel.isNotEmpty() -> FuelCalculationUtils.roundDecimal(periodFuel.sumOf { it.totalPrice }, 2)
            hasCoverageForZero && scopedFuelEntries.any { it.timestamp <= endMs } -> 0.0
            else -> null
        }

        val liters = when {
            periodFuel.isNotEmpty() -> FuelCalculationUtils.roundDecimal(periodFuel.sumOf { it.liters }, 2)
            hasCoverageForZero && scopedFuelEntries.any { it.timestamp <= endMs } -> 0.0
            else -> null
        }

        // Quilometragem real: prioriza deslocamentos concluídos no período; se ausentes, usa distância real dos ciclos ou variação real do odômetro nos abastecimentos
        val tripsKm = periodTrips.sumOf { trip ->
            val endKm = trip.endOdometer
            if (endKm != null && endKm.isFinite() && endKm > trip.startOdometer) {
                endKm - trip.startOdometer
            } else {
                0.0
            }
        }

        val periodCycles = homogeneousCycles
            .filter { it.first.endEntry.timestamp in startMs..endMs }

        val cyclesKm = periodCycles.sumOf { it.first.distanceKm }
        val fuelOdometerSpanKm = if (periodFuel.size >= 2) {
            (periodFuel.maxOf { it.odometer } - periodFuel.minOf { it.odometer }).coerceAtLeast(0.0)
        } else {
            0.0
        }

        val kmDriven = when {
            tripsKm > 0.0 -> FuelCalculationUtils.roundDecimal(tripsKm, 1)
            cyclesKm > 0.0 -> FuelCalculationUtils.roundDecimal(cyclesKm, 1)
            fuelOdometerSpanKm > 0.0 -> FuelCalculationUtils.roundDecimal(fuelOdometerSpanKm, 1)
            else -> null
        }

        // Consumo médio km/L apenas quando há ciclos fechados homogêneos de uma única família no período
        val avgKmL = if (periodCycles.isNotEmpty()) {
            val dominantFamily = periodCycles.groupBy { it.second }
                .maxByOrNull { (_, list) -> list.sumOf { it.first.distanceKm } }
                ?.key
            val sameFamily = periodCycles.filter { it.second == dominantFamily }.map { it.first }
            val dist = sameFamily.sumOf { it.distanceKm }
            val lit = sameFamily.sumOf { it.totalLiters }
            if (dist > 0.0 && lit > 0.0) FuelCalculationUtils.roundDecimal(dist / lit, 2) else null
        } else {
            null
        }

        return PeriodMetricsSummary(
            label = label,
            fuelSpent = fuelSpent,
            liters = liters,
            kmDriven = kmDriven,
            avgKmPerLiter = avgKmL,
            refuelCount = periodFuel.size,
            tripCount = periodTrips.size
        )
    }

    private fun computeMonthlyUsageCalendar(
        scopedFuelEntries: List<FuelEntryEntity>,
        validTrips: List<TripEntryEntity>,
        nowMs: Long,
        timeZone: TimeZone
    ): MonthlyUsageCalendar {
        val nowCal = calendarAt(nowMs, timeZone)
        val year = nowCal.get(Calendar.YEAR)
        val month = nowCal.get(Calendar.MONTH)
        val today = nowCal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

        val firstCal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDayColumn = (firstCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY).coerceIn(0, 6)
        val monthStartMs = firstCal.timeInMillis
        val monthEndMs = endOfDayMs(year, month, daysInMonth, timeZone)

        val monthFuelByDay = scopedFuelEntries
            .filter { it.timestamp in monthStartMs..monthEndMs }
            .groupBy { calendarAt(it.timestamp, timeZone).get(Calendar.DAY_OF_MONTH) }

        val monthTripsByDay = validTrips
            .filter { it.startTimestamp in monthStartMs..monthEndMs }
            .groupBy { calendarAt(it.startTimestamp, timeZone).get(Calendar.DAY_OF_MONTH) }

        val timeFmt = SimpleDateFormat("HH:mm", ptBrLocale).apply { this.timeZone = timeZone }
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", ptBrLocale).apply { this.timeZone = timeZone }

        // Calcula escore proporcional de atividade diária para escalar a intensidade visual com dados reais
        val rawScores = (1..daysInMonth).associateWith { day ->
            val fuels = monthFuelByDay[day].orEmpty()
            val trips = monthTripsByDay[day].orEmpty()
            val km = trips.sumOf { trip ->
                val endKm = trip.endOdometer
                if (endKm != null && endKm > trip.startOdometer) endKm - trip.startOdometer else 0.0
            }
            val spend = fuels.sumOf { it.totalPrice }
            val eventBase = (fuels.size + trips.size) * 15.0
            eventBase + km + (spend * 0.25)
        }
        val maxScore = rawScores.values.maxOrNull()?.takeIf { it > 0.0 } ?: 1.0

        var activeDays = 0
        var refuelDays = 0
        var tripDays = 0
        var totalFuelSpent = 0.0
        var totalTripKm = 0.0

        val cells = (1..daysInMonth).map { day ->
            val dayStartMs = Calendar.getInstance(timeZone).apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
                set(Calendar.DAY_OF_MONTH, day)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val fuels = monthFuelByDay[day].orEmpty()
            val trips = monthTripsByDay[day].orEmpty()
            val dayFuelSpent = FuelCalculationUtils.roundDecimal(fuels.sumOf { it.totalPrice }, 2)
            val dayFuelLiters = FuelCalculationUtils.roundDecimal(fuels.sumOf { it.liters }, 2)
            val dayTripKm = FuelCalculationUtils.roundDecimal(
                trips.sumOf { trip ->
                    val endKm = trip.endOdometer
                    if (endKm != null && endKm > trip.startOdometer) endKm - trip.startOdometer else 0.0
                },
                1
            )

            if (fuels.isNotEmpty()) refuelDays++
            if (trips.isNotEmpty()) tripDays++
            if (fuels.isNotEmpty() || trips.isNotEmpty()) activeDays++
            totalFuelSpent += dayFuelSpent
            totalTripKm += dayTripKm

            val activityType = when {
                fuels.isNotEmpty() && trips.isNotEmpty() -> CalendarDayActivityType.BOTH
                fuels.isNotEmpty() -> CalendarDayActivityType.REFUEL_ONLY
                trips.isNotEmpty() -> CalendarDayActivityType.TRIP_ONLY
                else -> CalendarDayActivityType.NONE
            }

            val score = rawScores[day] ?: 0.0
            val intensity = if (activityType == CalendarDayActivityType.NONE) {
                0f
            } else {
                (score / maxScore).toFloat().coerceIn(0.22f, 1f)
            }

            val records = buildList {
                fuels.forEach { entry ->
                    val tankTag = if (entry.isFullTank) "Tanque Cheio" else "Parcial"
                    add(
                        CalendarDayRecord(
                            timestampMs = entry.timestamp,
                            timeLabel = timeFmt.format(Date(entry.timestamp)),
                            category = "Abastecimento",
                            title = "${entry.fuelType} • $tankTag",
                            valueText = Formatters.formatCurrency(entry.totalPrice),
                            subtitle = "${Formatters.formatNumber(entry.liters, 2)} L • Odômetro ${Formatters.formatNumber(entry.odometer, 0)} km"
                        )
                    )
                }
                trips.forEach { trip ->
                    val dist = trip.endOdometer?.takeIf { it > trip.startOdometer }?.let { it - trip.startOdometer }
                    val valueStr = dist?.let { "${Formatters.formatNumber(it, 1)} km" } ?: "Em andamento"
                    add(
                        CalendarDayRecord(
                            timestampMs = trip.startTimestamp,
                            timeLabel = timeFmt.format(Date(trip.startTimestamp)),
                            category = "Deslocamento",
                            title = "${trip.origin} → ${trip.destination}",
                            valueText = valueStr,
                            subtitle = if (trip.purpose.equals("TRABALHO", ignoreCase = true)) "Uso profissional" else "Uso pessoal"
                        )
                    )
                }
            }.sortedBy { it.timestampMs }

            CalendarDayCell(
                dayOfMonth = day,
                dateMillis = dayStartMs,
                dateLabel = dateFmt.format(Date(dayStartMs)),
                isToday = day == today,
                isFuture = day > today,
                refuelCount = fuels.size,
                fuelSpent = dayFuelSpent,
                fuelLiters = dayFuelLiters,
                tripCount = trips.size,
                tripKm = dayTripKm,
                activityType = activityType,
                intensityFraction = intensity,
                records = records
            )
        }

        return MonthlyUsageCalendar(
            year = year,
            monthNumber = month + 1,
            monthTitle = formatMonthTitle(year, month, timeZone),
            firstDayOfWeekColumn = firstDayColumn,
            daysInMonth = daysInMonth,
            todayDayOfMonth = today,
            activeDaysCount = activeDays,
            refuelDaysCount = refuelDays,
            tripDaysCount = tripDays,
            totalMonthFuelSpent = FuelCalculationUtils.roundDecimal(totalFuelSpent, 2),
            totalMonthTripKm = FuelCalculationUtils.roundDecimal(totalTripKm, 1),
            days = cells
        )
    }

    private fun computeUnusualVariations(
        scopedFuelEntries: List<FuelEntryEntity>,
        homogeneousCycles: List<Pair<FuelConsumptionCycle, String>>,
        preferredFuelFamily: String?,
        spendProjection: MonthlySpendProjection,
        periodComparison: EquivalentPeriodComparison,
        nowMs: Long,
        timeZone: TimeZone
    ): UnusualVariationReport {
        val alerts = mutableListOf<UnusualVariationAlert>()
        var checksEvaluated = 0

        val nowCal = calendarAt(nowMs, timeZone)
        val curYear = nowCal.get(Calendar.YEAR)
        val curMonth = nowCal.get(Calendar.MONTH)
        val curMonthKey = curYear * 12 + curMonth

        // 1. Gasto diário do mês atual vs média histórica de meses anteriores (mínimo 2 meses anteriores)
        val historicalMonths = scopedFuelEntries
            .filter { it.totalPrice > 0.0 }
            .groupBy { entry ->
                val c = calendarAt(entry.timestamp, timeZone)
                c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
            }
            .filterKeys { it < curMonthKey }

        val currentDailyRate = spendProjection.dailyAverageRate
        if (spendProjection.status == SpendProjectionStatus.AVAILABLE &&
            currentDailyRate != null &&
            historicalMonths.size >= 2
        ) {
            checksEvaluated++
            val historicalRates = historicalMonths.map { (monthKey, entries) ->
                val y = monthKey / 12
                val m = monthKey % 12
                val days = Calendar.getInstance(timeZone).apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, 1)
                }.getActualMaximum(Calendar.DAY_OF_MONTH)
                entries.sumOf { it.totalPrice } / days.toDouble()
            }
            val avgHistRate = historicalRates.average()
            if (avgHistRate > 0.0) {
                val pctAbove = ((currentDailyRate - avgHistRate) / avgHistRate) * 100.0
                if (pctAbove >= SPEND_SPIKE_THRESHOLD_PCT) {
                    alerts.add(
                        UnusualVariationAlert(
                            id = "spend_above_historical",
                            type = VariationAlertType.SPEND_ABOVE_HISTORICAL,
                            severity = VariationSeverity.ATTENTION,
                            headline = "Gasto superior à média histórica",
                            summary = "Ritmo diário atual ${Formatters.formatNumber(pctAbove, 1)}% acima da média dos últimos ${historicalMonths.size} meses registrados.",
                            deltaBadge = "+${Formatters.formatNumber(pctAbove, 1)}%",
                            justificationDetails = listOf(
                                "Ritmo diário atual: ${Formatters.formatCurrency(currentDailyRate)}/dia (${spendProjection.daysElapsed} dias decorridos)",
                                "Média histórica diária: ${Formatters.formatCurrency(avgHistRate)}/dia (${historicalMonths.size} meses anteriores)",
                                "Total acumulado no mês: ${Formatters.formatCurrency(spendProjection.spentSoFar)} em ${spendProjection.refuelCountInMonth} abastecimento(s)"
                            )
                        )
                    )
                }
            }
        }

        // 2. Desvio expressivo no consumo (km/L) em ciclos fechados homogêneos (mínimo 4 ciclos do mesmo combustível)
        val targetFamily = preferredFuelFamily?.takeIf { fam -> homogeneousCycles.any { it.second == fam } }
            ?: homogeneousCycles.lastOrNull()?.second
        val sameFamilyCycles = if (targetFamily != null) {
            homogeneousCycles.filter { it.second == targetFamily }.map { it.first }
        } else {
            emptyList()
        }

        if (sameFamilyCycles.size >= 4 && targetFamily != null) {
            checksEvaluated++
            val latest = sameFamilyCycles.last()
            val prior = sameFamilyCycles.dropLast(1)
            val priorDist = prior.sumOf { it.distanceKm }
            val priorLiters = prior.sumOf { it.totalLiters }
            val baselineKmL = if (priorLiters > 0.0) priorDist / priorLiters else 0.0
            if (baselineKmL > 0.0) {
                val deltaPct = ((latest.kmPerLiter - baselineKmL) / baselineKmL) * 100.0
                val dateFmt = SimpleDateFormat("dd/MM/yyyy", ptBrLocale).apply { this.timeZone = timeZone }
                if (deltaPct <= CONSUMPTION_DROP_THRESHOLD_PCT) {
                    alerts.add(
                        UnusualVariationAlert(
                            id = "consumption_above_recent_pattern",
                            type = VariationAlertType.CONSUMPTION_SHIFT,
                            severity = VariationSeverity.ATTENTION,
                            headline = "Consumo acima do padrão recente",
                            summary = "O último ciclo fechado de $targetFamily apresentou rendimento ${Formatters.formatNumber(abs(deltaPct), 1)}% inferior à média histórica do mesmo combustível.",
                            deltaBadge = "${Formatters.formatNumber(deltaPct, 1)}%",
                            justificationDetails = listOf(
                                "Último ciclo (${dateFmt.format(Date(latest.endEntry.timestamp))}): ${Formatters.formatNumber(latest.kmPerLiter, 2)} km/L",
                                "Base anterior ($targetFamily, ${prior.size} ciclos): ${Formatters.formatNumber(baselineKmL, 2)} km/L",
                                "Trecho do último ciclo: ${Formatters.formatNumber(latest.distanceKm, 1)} km com ${Formatters.formatNumber(latest.totalLiters, 2)} L"
                            )
                        )
                    )
                } else if (deltaPct >= CONSUMPTION_GAIN_THRESHOLD_PCT) {
                    alerts.add(
                        UnusualVariationAlert(
                            id = "consumption_positive_variation",
                            type = VariationAlertType.CONSUMPTION_SHIFT,
                            severity = VariationSeverity.INFO,
                            headline = "Variação relevante identificada",
                            summary = "O último ciclo fechado de $targetFamily registrou rendimento ${Formatters.formatNumber(deltaPct, 1)}% superior à média histórica do mesmo combustível.",
                            deltaBadge = "+${Formatters.formatNumber(deltaPct, 1)}%",
                            justificationDetails = listOf(
                                "Último ciclo (${dateFmt.format(Date(latest.endEntry.timestamp))}): ${Formatters.formatNumber(latest.kmPerLiter, 2)} km/L",
                                "Base anterior ($targetFamily, ${prior.size} ciclos): ${Formatters.formatNumber(baselineKmL, 2)} km/L",
                                "Trecho do último ciclo: ${Formatters.formatNumber(latest.distanceKm, 1)} km com ${Formatters.formatNumber(latest.totalLiters, 2)} L"
                            )
                        )
                    )
                }
            }
        }

        // 3. Mudança expressiva de quilometragem entre períodos equivalentes
        val curKm = periodComparison.currentPeriod.kmDriven
        val prevKm = periodComparison.previousPeriod.kmDriven
        if (curKm != null && prevKm != null && prevKm >= 20.0) {
            checksEvaluated++
            val kmDeltaPct = ((curKm - prevKm) / prevKm) * 100.0
            if (abs(kmDeltaPct) >= DISTANCE_SHIFT_THRESHOLD_PCT) {
                val direction = if (kmDeltaPct > 0.0) "aumento" else "redução"
                val sign = if (kmDeltaPct >= 0.0) "+" else ""
                alerts.add(
                    UnusualVariationAlert(
                        id = "distance_period_shift",
                        type = VariationAlertType.DISTANCE_VARIATION,
                        severity = VariationSeverity.INFO,
                        headline = "Variação relevante identificada",
                        summary = "Houve $direction de ${Formatters.formatNumber(abs(kmDeltaPct), 1)}% na quilometragem frente ao período anterior de ${periodComparison.durationDays} dia(s).",
                        deltaBadge = "$sign${Formatters.formatNumber(kmDeltaPct, 1)}%",
                        justificationDetails = listOf(
                            "${periodComparison.currentPeriod.label}: ${Formatters.formatNumber(curKm, 1)} km",
                            "${periodComparison.previousPeriod.label}: ${Formatters.formatNumber(prevKm, 1)} km",
                            "Comparação normalizada sobre ${periodComparison.durationDays} dia(s) equivalentes"
                        )
                    )
                )
            }
        }

        // 4. Alteração relevante na frequência de abastecimento (intervalo médio em dias, mínimo 4 intervalos)
        if (scopedFuelEntries.size >= 5) {
            val intervalsDays = scopedFuelEntries.zipWithNext { a, b ->
                ((b.timestamp - a.timestamp).toDouble() / DAY_MS.toDouble())
            }.filter { it >= 0.5 }
            if (intervalsDays.size >= 4) {
                checksEvaluated++
                val latestGap = intervalsDays.last()
                val priorAvgGap = intervalsDays.dropLast(1).average()
                if (priorAvgGap >= 1.0 && abs(latestGap - priorAvgGap) >= 2.0) {
                    val gapDeltaPct = ((latestGap - priorAvgGap) / priorAvgGap) * 100.0
                    if (abs(gapDeltaPct) >= REFUEL_INTERVAL_SHIFT_THRESHOLD_PCT) {
                        val patternDesc = if (gapDeltaPct < 0.0) {
                            "Intervalo mais curto entre os últimos abastecimentos"
                        } else {
                            "Intervalo mais longo entre os últimos abastecimentos"
                        }
                        val sign = if (gapDeltaPct >= 0.0) "+" else ""
                        alerts.add(
                            UnusualVariationAlert(
                                id = "refuel_frequency_shift",
                                type = VariationAlertType.REFUEL_FREQUENCY_SHIFT,
                                severity = VariationSeverity.INFO,
                                headline = "Variação relevante identificada",
                                summary = "$patternDesc (${Formatters.formatNumber(latestGap, 1)} dias vs média de ${Formatters.formatNumber(priorAvgGap, 1)} dias).",
                                deltaBadge = "$sign${Formatters.formatNumber(gapDeltaPct, 0)}%",
                                justificationDetails = listOf(
                                    "Último intervalo entre abastecimentos: ${Formatters.formatNumber(latestGap, 1)} dia(s)",
                                    "Média histórica anterior (${intervalsDays.size - 1} intervalos): ${Formatters.formatNumber(priorAvgGap, 1)} dia(s)",
                                    "Análise baseada exclusivamente nas datas reais dos abastecimentos"
                                )
                            )
                        )
                    }
                }
            }
        }

        if (checksEvaluated == 0) {
            return UnusualVariationReport(
                hasSufficientHistory = false,
                statusMessage = "Histórico insuficiente para análise",
                alerts = emptyList(),
                analyzedChecksCount = 0
            )
        }

        val statusMessage = if (alerts.isEmpty()) {
            "Padrão dentro da faixa histórica recente ($checksEvaluated indicador(es) verificado(s))."
        } else {
            "${alerts.size} variação(ões) relevante(s) identificada(s) a partir do histórico real."
        }

        return UnusualVariationReport(
            hasSufficientHistory = true,
            statusMessage = statusMessage,
            alerts = alerts,
            analyzedChecksCount = checksEvaluated
        )
    }

    private fun calendarAt(ms: Long, timeZone: TimeZone): Calendar =
        Calendar.getInstance(timeZone).apply { timeInMillis = ms }

    private fun startOfMonthMs(year: Int, month: Int, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun endOfDayMs(year: Int, month: Int, day: Int, timeZone: TimeZone): Long =
        Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

    private fun formatMonthTitle(year: Int, month: Int, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val raw = SimpleDateFormat("MMMM yyyy", ptBrLocale).apply { this.timeZone = timeZone }.format(cal.time)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(ptBrLocale) else it.toString() }
    }

    private fun formatMonthShort(year: Int, month: Int, timeZone: TimeZone): String {
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val raw = SimpleDateFormat("MMM/yy", ptBrLocale).apply { this.timeZone = timeZone }.format(cal.time)
            .replace(".", "")
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(ptBrLocale) else it.toString() }
    }
}
