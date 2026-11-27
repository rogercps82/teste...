package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

enum class IntervalOdometerStatus {
    VALID,
    MISSING_ODOMETER,
    EQUAL_ODOMETER,
    REGRESSIVE_ODOMETER
}

enum class RefuelForecastConfidence(val label: String) {
    INSUFFICIENT("Insuficiente"),
    LOW("Baixa"),
    MODERATE("Moderada"),
    HIGH("Alta")
}

data class RefuelIntervalRecord(
    val id: String,
    val previousEntryId: Long,
    val nextEntryId: Long,
    val previousTimestampMs: Long,
    val nextTimestampMs: Long,
    val elapsedMs: Long,
    val daysBetween: Double,
    val previousFuelType: String,
    val nextFuelType: String,
    val previousFuelSubtype: FuelSubtype?,
    val nextFuelSubtype: FuelSubtype?,
    val previousFuelFamily: FuelFamily?,
    val nextFuelFamily: FuelFamily?,
    val nextLiters: Double,
    val nextTotalPrice: Double,
    val nextIsFullTank: Boolean,
    val previousIsFullTank: Boolean,
    val previousGasStation: String,
    val nextGasStation: String,
    val previousOdometer: Double?,
    val nextOdometer: Double?,
    val distanceKm: Double?,
    val odometerStatus: IntervalOdometerStatus
) {
    val isSameDayOrZero: Boolean
        get() = elapsedMs == 0L

    val hasReliableDistance: Boolean
        get() = distanceKm != null && odometerStatus == IntervalOdometerStatus.VALID

    val hasReliableFuelClassification: Boolean
        get() = nextFuelSubtype != null && nextFuelFamily != null
}

data class RefuelDistanceSummary(
    val reliableIntervalsCount: Int = 0,
    val unreliableIntervalsCount: Int = 0,
    val missingOdometerCount: Int = 0,
    val equalOdometerCount: Int = 0,
    val regressiveOdometerCount: Int = 0,
    val averageDistanceKm: Double? = null,
    val medianDistanceKm: Double? = null,
    val minDistanceKm: Double? = null,
    val maxDistanceKm: Double? = null,
    val totalReliableDistanceKm: Double = 0.0
)

data class IntervalDistributionBucket(
    val key: String,
    val label: String,
    val count: Int,
    val percentage: Double
)

data class MonthlyRefuelFrequency(
    val monthKey: String,
    val monthLabel: String,
    val year: Int,
    val month: Int,
    val monthStartMs: Long,
    val monthEndMs: Long,
    val refuelCount: Int,
    val fullTankCount: Int,
    val partialCount: Int,
    val totalLiters: Double,
    val totalSpent: Double,
    val averageDaysBetweenInMonth: Double?,
    val intervalsEndingInMonthCount: Int,
    val entryIds: List<Long>
)

data class FuelSubtypeIntervalStats(
    val subtype: FuelSubtype,
    val family: FuelFamily,
    val displayName: String,
    val intervalCount: Int = 0,
    val averageDays: Double? = null,
    val medianDays: Double? = null,
    val minDays: Double? = null,
    val maxDays: Double? = null,
    val distanceSummary: RefuelDistanceSummary = RefuelDistanceSummary(),
    val intervals: List<RefuelIntervalRecord> = emptyList()
)

data class FuelFamilyIntervalStats(
    val family: FuelFamily,
    val displayName: String,
    val intervalCount: Int = 0,
    val averageDays: Double? = null,
    val medianDays: Double? = null,
    val minDays: Double? = null,
    val maxDays: Double? = null,
    val distanceSummary: RefuelDistanceSummary = RefuelDistanceSummary(),
    val subtypes: List<FuelSubtypeIntervalStats> = emptyList(),
    val intervals: List<RefuelIntervalRecord> = emptyList()
)

data class NextRefuelWindowForecast(
    val isAvailable: Boolean = false,
    val confidence: RefuelForecastConfidence = RefuelForecastConfidence.INSUFFICIENT,
    val intervalsUsedCount: Int = 0,
    val anchorLastRefuelTimestampMs: Long? = null,
    val estimatedCenterDays: Double? = null,
    val windowHalfWidthDays: Double? = null,
    val estimatedStartDateMs: Long? = null,
    val estimatedCenterDateMs: Long? = null,
    val estimatedEndDateMs: Long? = null,
    val dispersionCoefficient: Double? = null,
    val summaryMessage: String = "Histórico insuficiente para estimar a próxima janela provável de abastecimento.",
    val statisticalDisclaimer: String = "Estimativa estatística baseada na frequência histórica de registros. Não indica nível do tanque nem necessidade obrigatória de abastecimento."
)

data class RefuelFrequencyReport(
    val periodLabel: String = FuelPeriodFilter.ALL.label,
    val periodStartMs: Long? = null,
    val periodEndMs: Long? = null,
    val validEntriesCount: Int = 0,
    val fullTankEntriesCount: Int = 0,
    val partialEntriesCount: Int = 0,
    val validIntervalsCount: Int = 0,
    val hasEnoughIntervals: Boolean = false,
    val insufficientDataMessage: String? = "São necessários ao menos 2 abastecimentos válidos no período para calcular intervalos.",
    val averageDays: Double? = null,
    val medianDays: Double? = null,
    val minDays: Double? = null,
    val maxDays: Double? = null,
    val standardDeviationDays: Double? = null,
    val averageRefuelsPerMonth: Double? = null,
    val monthsObservedCount: Int = 0,
    val distanceSummary: RefuelDistanceSummary = RefuelDistanceSummary(),
    val distribution: List<IntervalDistributionBucket> = emptyList(),
    val monthlyFrequencies: List<MonthlyRefuelFrequency> = emptyList(),
    val familyStats: List<FuelFamilyIntervalStats> = emptyList(),
    val subtypeStats: List<FuelSubtypeIntervalStats> = emptyList(),
    val intervals: List<RefuelIntervalRecord> = emptyList(),
    val nextWindowForecast: NextRefuelWindowForecast = NextRefuelWindowForecast(),
    val deletedEntriesExcludedCount: Int = 0,
    val duplicateEntriesExcludedCount: Int = 0,
    val invalidEntriesExcludedCount: Int = 0,
    val unclassifiedFuelIntervalsCount: Int = 0
) {
    val activeFamilyStats: List<FuelFamilyIntervalStats>
        get() = familyStats.filter { it.intervalCount > 0 }

    val activeSubtypeStats: List<FuelSubtypeIntervalStats>
        get() = subtypeStats.filter { it.intervalCount > 0 }

    fun familyStatsFor(family: FuelFamily): FuelFamilyIntervalStats? =
        familyStats.firstOrNull { it.family == family }

    fun subtypeStatsFor(subtype: FuelSubtype): FuelSubtypeIntervalStats? =
        subtypeStats.firstOrNull { it.subtype == subtype }

    fun intervalsForMonth(monthKey: String): List<RefuelIntervalRecord> {
        val month = monthlyFrequencies.firstOrNull { it.monthKey == monthKey } ?: return emptyList()
        return intervals.filter { it.nextTimestampMs in month.monthStartMs..month.monthEndMs }
    }
}

/**
 * Motor analítico temporal puro e determinístico para frequência e intervalos de abastecimento
 * (AUTOVEX 2.0 — Etapa 2-F).
 *
 * Regras rigorosas:
 * - Sem dependência de Android, banco de dados ou rede.
 * - Considera apenas registros ativos com deletedAt == null.
 * - Inclui abastecimentos completos e parciais (mede frequência de registros, não consumo km/L).
 * - Deduplica registros por ID (e syncUuid quando id == 0).
 * - Ordena cronologicamente; trata datas iguais como intervalo zero (nunca gera intervalo negativo).
 * - Rejeita datas inválidas e registros com litros/valores inválidos sem fabricar dados.
 * - Calcula quilometragem entre abastecimentos somente quando ambos os odômetros são válidos e crescentes.
 * - Nunca substitui odômetro ausente por quilometragem reconciliada e nunca infere nível de tanque.
 * - Respeita estritamente os limites de período recebidos sem buscar registros fora do filtro ativo.
 */
object RefuelFrequencyEngine {

    const val DAY_MS: Long = 24L * 60L * 60L * 1000L

    // Limites determinísticos para rejeitar datas corrompidas (antes de 01/01/2000 ou após 01/01/2100)
    const val MIN_VALID_TIMESTAMP_MS: Long = 946_684_800_000L
    const val MAX_VALID_TIMESTAMP_MS: Long = 4_102_444_800_000L

    private const val MIN_INTERVALS_FOR_FORECAST = 3
    private val localeBr = Locale.forLanguageTag("pt-BR")

    private val orderedFamilies: List<FuelFamily> = listOf(
        FuelFamily.GASOLINA,
        FuelFamily.ETANOL,
        FuelFamily.DIESEL,
        FuelFamily.GNV,
        FuelFamily.OUTROS
    )

    private val subtypesByFamily: Map<FuelFamily, List<FuelSubtype>> = mapOf(
        FuelFamily.GASOLINA to listOf(FuelSubtype.GASOLINA_COMUM, FuelSubtype.GASOLINA_ADITIVADA),
        FuelFamily.ETANOL to listOf(FuelSubtype.ETANOL),
        FuelFamily.DIESEL to listOf(FuelSubtype.DIESEL_S10, FuelSubtype.DIESEL_S500),
        FuelFamily.GNV to listOf(FuelSubtype.GNV),
        FuelFamily.OUTROS to listOf(FuelSubtype.OUTROS)
    )

    fun isValidTimestamp(timestampMs: Long): Boolean {
        return timestampMs in MIN_VALID_TIMESTAMP_MS..MAX_VALID_TIMESTAMP_MS
    }

    fun isValidOdometer(odometer: Double): Boolean {
        return odometer.isFinite() && odometer > 0.0
    }

    fun analyzeForChartPeriod(
        entries: List<FuelEntryEntity>,
        chartPeriod: ChartPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): RefuelFrequencyReport {
        val dateRange = ChartsDomainUtils.resolveDateRange(
            filter = chartPeriod,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )
        return analyze(
            entries = entries,
            periodLabel = chartPeriod.label,
            rangeStartMs = dateRange.startMs,
            rangeEndMs = dateRange.endMs
        )
    }

    fun analyzeForFuelPeriod(
        entries: List<FuelEntryEntity>,
        periodFilter: FuelPeriodFilter = FuelPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        customPeriodLabel: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): RefuelFrequencyReport {
        val (startMs, endMs) = FuelRefuelStatsEngine.resolveFuelPeriodBounds(
            period = periodFilter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )
        val effectiveLabel = if (!customPeriodLabel.isNullOrBlank() && (customStartMs != null || customEndMs != null)) {
            customPeriodLabel
        } else {
            periodFilter.label
        }
        return analyze(
            entries = entries,
            periodLabel = effectiveLabel,
            rangeStartMs = startMs,
            rangeEndMs = endMs
        )
    }

    fun analyze(
        entries: List<FuelEntryEntity>,
        periodLabel: String = FuelPeriodFilter.ALL.label,
        rangeStartMs: Long? = null,
        rangeEndMs: Long? = null
    ): RefuelFrequencyReport {
        val deletedExcludedCount = entries.count { it.deletedAt != null }
        val nonDeleted = entries.filter { it.deletedAt == null }

        val (deduplicated, duplicatesRemoved) = deduplicateByIdentity(nonDeleted)

        var invalidExcludedCount = 0
        val structurallyValid = mutableListOf<FuelEntryEntity>()
        for (entry in deduplicated) {
            val validDate = isValidTimestamp(entry.timestamp)
            val validLiters = entry.liters.isFinite() && entry.liters > 0.0
            val validPrice = entry.totalPrice.isFinite() && entry.totalPrice >= 0.0
            if (validDate && validLiters && validPrice) {
                structurallyValid.add(entry)
            } else {
                invalidExcludedCount++
            }
        }

        // Respeita rigorosamente o período selecionado sem buscar registros fora do filtro ativo
        val entriesInPeriod = structurallyValid
            .filter { entry ->
                (rangeStartMs == null || entry.timestamp >= rangeStartMs) &&
                    (rangeEndMs == null || entry.timestamp <= rangeEndMs)
            }
            .sortedWith(
                compareBy<FuelEntryEntity>(
                    { it.timestamp },
                    { if (isValidOdometer(it.odometer)) it.odometer else Double.MAX_VALUE },
                    { it.id }
                )
            )

        val validEntriesCount = entriesInPeriod.size
        val fullTankEntriesCount = entriesInPeriod.count { it.isFullTank }
        val partialEntriesCount = validEntriesCount - fullTankEntriesCount

        val intervals = buildConsecutiveIntervals(entriesInPeriod)
        val validIntervalsCount = intervals.size
        val hasEnoughIntervals = validIntervalsCount > 0

        val daysSeries = intervals.map { it.daysBetween }
        val averageDays = computeMean(daysSeries)
        val medianDays = computeMedian(daysSeries)
        val minDays = daysSeries.minOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) }
        val maxDays = daysSeries.maxOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) }
        val stdDevDays = computePopulationStdDev(daysSeries)

        val distanceSummary = summarizeDistances(intervals)
        val distribution = buildDistribution(intervals)
        val monthlyFrequencies = buildMonthlyFrequencies(entriesInPeriod, intervals)
        val monthsObservedCount = monthlyFrequencies.size
        val averageRefuelsPerMonth = if (monthsObservedCount > 0) {
            FuelCalculationUtils.roundDecimal(
                validEntriesCount.toDouble() / monthsObservedCount.toDouble(),
                2
            )
        } else {
            null
        }

        val unclassifiedFuelIntervalsCount = intervals.count { !it.hasReliableFuelClassification }
        val (familyStats, subtypeStats) = buildFuelBreakdown(intervals)

        val lastEntryTimestamp = entriesInPeriod.lastOrNull()?.timestamp
        val forecast = buildNextWindowForecast(
            intervals = intervals,
            anchorLastRefuelTimestampMs = lastEntryTimestamp,
            periodLabel = periodLabel
        )

        val insufficientMessage = when {
            validEntriesCount == 0 ->
                "Nenhum abastecimento válido encontrado no período ($periodLabel)."
            validEntriesCount == 1 ->
                "Apenas 1 abastecimento válido no período ($periodLabel). Registre ao menos 2 abastecimentos no recorte para calcular intervalos."
            else -> null
        }

        return RefuelFrequencyReport(
            periodLabel = periodLabel,
            periodStartMs = rangeStartMs,
            periodEndMs = rangeEndMs,
            validEntriesCount = validEntriesCount,
            fullTankEntriesCount = fullTankEntriesCount,
            partialEntriesCount = partialEntriesCount,
            validIntervalsCount = validIntervalsCount,
            hasEnoughIntervals = hasEnoughIntervals,
            insufficientDataMessage = insufficientMessage,
            averageDays = averageDays,
            medianDays = medianDays,
            minDays = minDays,
            maxDays = maxDays,
            standardDeviationDays = stdDevDays,
            averageRefuelsPerMonth = averageRefuelsPerMonth,
            monthsObservedCount = monthsObservedCount,
            distanceSummary = distanceSummary,
            distribution = distribution,
            monthlyFrequencies = monthlyFrequencies,
            familyStats = familyStats,
            subtypeStats = subtypeStats,
            intervals = intervals,
            nextWindowForecast = forecast,
            deletedEntriesExcludedCount = deletedExcludedCount,
            duplicateEntriesExcludedCount = duplicatesRemoved,
            invalidEntriesExcludedCount = invalidExcludedCount,
            unclassifiedFuelIntervalsCount = unclassifiedFuelIntervalsCount
        )
    }

    private fun buildConsecutiveIntervals(sortedEntries: List<FuelEntryEntity>): List<RefuelIntervalRecord> {
        if (sortedEntries.size < 2) return emptyList()
        val result = ArrayList<RefuelIntervalRecord>(sortedEntries.size - 1)
        for (i in 1 until sortedEntries.size) {
            val prev = sortedEntries[i - 1]
            val next = sortedEntries[i]
            val elapsedMs = next.timestamp - prev.timestamp
            if (elapsedMs < 0L) continue

            val daysBetween = FuelCalculationUtils.roundDecimal(
                elapsedMs.toDouble() / DAY_MS.toDouble(),
                2
            )

            val prevSubtype = FuelRefuelStatsEngine.classifyFuelType(prev.fuelType)
            val nextSubtype = FuelRefuelStatsEngine.classifyFuelType(next.fuelType)

            val prevOdoValid = isValidOdometer(prev.odometer)
            val nextOdoValid = isValidOdometer(next.odometer)
            val (distanceKm, odoStatus) = when {
                !prevOdoValid || !nextOdoValid -> null to IntervalOdometerStatus.MISSING_ODOMETER
                next.odometer < prev.odometer -> null to IntervalOdometerStatus.REGRESSIVE_ODOMETER
                next.odometer == prev.odometer -> null to IntervalOdometerStatus.EQUAL_ODOMETER
                else -> FuelCalculationUtils.roundDecimal(next.odometer - prev.odometer, 1) to IntervalOdometerStatus.VALID
            }

            result.add(
                RefuelIntervalRecord(
                    id = "int_${prev.id}_${next.id}_${i}",
                    previousEntryId = prev.id,
                    nextEntryId = next.id,
                    previousTimestampMs = prev.timestamp,
                    nextTimestampMs = next.timestamp,
                    elapsedMs = elapsedMs,
                    daysBetween = daysBetween,
                    previousFuelType = prev.fuelType.trim(),
                    nextFuelType = next.fuelType.trim(),
                    previousFuelSubtype = prevSubtype,
                    nextFuelSubtype = nextSubtype,
                    previousFuelFamily = prevSubtype?.family,
                    nextFuelFamily = nextSubtype?.family,
                    nextLiters = FuelCalculationUtils.roundDecimal(next.liters, 2),
                    nextTotalPrice = FuelCalculationUtils.roundDecimal(next.totalPrice, 2),
                    nextIsFullTank = next.isFullTank,
                    previousIsFullTank = prev.isFullTank,
                    previousGasStation = prev.gasStation.trim(),
                    nextGasStation = next.gasStation.trim(),
                    previousOdometer = if (prevOdoValid) prev.odometer else null,
                    nextOdometer = if (nextOdoValid) next.odometer else null,
                    distanceKm = distanceKm,
                    odometerStatus = odoStatus
                )
            )
        }
        return result
    }

    private fun buildFuelBreakdown(
        intervals: List<RefuelIntervalRecord>
    ): Pair<List<FuelFamilyIntervalStats>, List<FuelSubtypeIntervalStats>> {
        val intervalsBySubtype = intervals
            .filter { it.nextFuelSubtype != null }
            .groupBy { it.nextFuelSubtype!! }

        val allSubtypeStats = mutableListOf<FuelSubtypeIntervalStats>()
        val familyStatsList = orderedFamilies.map { family ->
            val familySubtypes = subtypesByFamily[family].orEmpty()
            val subtypeModels = familySubtypes.map { subtype ->
                val bucket = intervalsBySubtype[subtype].orEmpty()
                val days = bucket.map { it.daysBetween }
                val model = FuelSubtypeIntervalStats(
                    subtype = subtype,
                    family = family,
                    displayName = subtype.displayName,
                    intervalCount = bucket.size,
                    averageDays = computeMean(days),
                    medianDays = computeMedian(days),
                    minDays = days.minOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) },
                    maxDays = days.maxOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) },
                    distanceSummary = summarizeDistances(bucket),
                    intervals = bucket
                )
                allSubtypeStats.add(model)
                model
            }

            val familyIntervals = intervals.filter { it.nextFuelFamily == family }
            val familyDays = familyIntervals.map { it.daysBetween }
            FuelFamilyIntervalStats(
                family = family,
                displayName = family.displayName,
                intervalCount = familyIntervals.size,
                averageDays = computeMean(familyDays),
                medianDays = computeMedian(familyDays),
                minDays = familyDays.minOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) },
                maxDays = familyDays.maxOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 2) },
                distanceSummary = summarizeDistances(familyIntervals),
                subtypes = subtypeModels,
                intervals = familyIntervals
            )
        }

        return familyStatsList to allSubtypeStats
    }

    private fun summarizeDistances(intervals: List<RefuelIntervalRecord>): RefuelDistanceSummary {
        if (intervals.isEmpty()) return RefuelDistanceSummary()
        val reliable = intervals.mapNotNull { it.distanceKm }
        val missingCount = intervals.count { it.odometerStatus == IntervalOdometerStatus.MISSING_ODOMETER }
        val equalCount = intervals.count { it.odometerStatus == IntervalOdometerStatus.EQUAL_ODOMETER }
        val regressiveCount = intervals.count { it.odometerStatus == IntervalOdometerStatus.REGRESSIVE_ODOMETER }

        return RefuelDistanceSummary(
            reliableIntervalsCount = reliable.size,
            unreliableIntervalsCount = intervals.size - reliable.size,
            missingOdometerCount = missingCount,
            equalOdometerCount = equalCount,
            regressiveOdometerCount = regressiveCount,
            averageDistanceKm = computeMean(reliable)?.let { FuelCalculationUtils.roundDecimal(it, 1) },
            medianDistanceKm = computeMedian(reliable)?.let { FuelCalculationUtils.roundDecimal(it, 1) },
            minDistanceKm = reliable.minOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 1) },
            maxDistanceKm = reliable.maxOrNull()?.let { FuelCalculationUtils.roundDecimal(it, 1) },
            totalReliableDistanceKm = FuelCalculationUtils.roundDecimal(reliable.sum(), 1)
        )
    }

    private fun buildDistribution(intervals: List<RefuelIntervalRecord>): List<IntervalDistributionBucket> {
        val total = intervals.size
        fun pct(count: Int): Double = if (total > 0) {
            FuelCalculationUtils.roundDecimal((count.toDouble() / total.toDouble()) * 100.0, 1)
        } else {
            0.0
        }

        val c0to3 = intervals.count { it.daysBetween <= 3.0 }
        val c4to7 = intervals.count { it.daysBetween > 3.0 && it.daysBetween <= 7.0 }
        val c8to14 = intervals.count { it.daysBetween > 7.0 && it.daysBetween <= 14.0 }
        val c15to30 = intervals.count { it.daysBetween > 14.0 && it.daysBetween <= 30.0 }
        val c31plus = intervals.count { it.daysBetween > 30.0 }

        return listOf(
            IntervalDistributionBucket("0_3", "0–3 dias", c0to3, pct(c0to3)),
            IntervalDistributionBucket("4_7", "4–7 dias", c4to7, pct(c4to7)),
            IntervalDistributionBucket("8_14", "8–14 dias", c8to14, pct(c8to14)),
            IntervalDistributionBucket("15_30", "15–30 dias", c15to30, pct(c15to30)),
            IntervalDistributionBucket("31_plus", "31+ dias", c31plus, pct(c31plus))
        )
    }

    private fun buildMonthlyFrequencies(
        sortedEntries: List<FuelEntryEntity>,
        intervals: List<RefuelIntervalRecord>
    ): List<MonthlyRefuelFrequency> {
        if (sortedEntries.isEmpty()) return emptyList()

        val labelFormatter = SimpleDateFormat("MMM/yy", localeBr)
        val grouped = LinkedHashMap<String, MutableList<FuelEntryEntity>>()
        val cal = Calendar.getInstance()

        for (entry in sortedEntries) {
            cal.timeInMillis = entry.timestamp
            val year = cal.get(Calendar.YEAR)
            val monthOneBased = cal.get(Calendar.MONTH) + 1
            val key = String.format(Locale.US, "%04d-%02d", year, monthOneBased)
            grouped.getOrPut(key) { mutableListOf() }.add(entry)
        }

        return grouped.entries.map { (monthKey, monthEntries) ->
            val parts = monthKey.split("-")
            val year = parts[0].toInt()
            val monthOneBased = parts[1].toInt()

            val startCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthOneBased - 1)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startMs = startCal.timeInMillis

            val endCal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, monthOneBased - 1)
                set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            val endMs = endCal.timeInMillis

            val rawLabel = labelFormatter.format(Date(startMs)).replace(".", "")
            val formattedLabel = rawLabel.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(localeBr) else ch.toString()
            }

            val monthIntervals = intervals.filter { it.nextTimestampMs in startMs..endMs }
            val fullCount = monthEntries.count { it.isFullTank }

            MonthlyRefuelFrequency(
                monthKey = monthKey,
                monthLabel = formattedLabel,
                year = year,
                month = monthOneBased,
                monthStartMs = startMs,
                monthEndMs = endMs,
                refuelCount = monthEntries.size,
                fullTankCount = fullCount,
                partialCount = monthEntries.size - fullCount,
                totalLiters = FuelCalculationUtils.roundDecimal(monthEntries.sumOf { it.liters }, 2),
                totalSpent = FuelCalculationUtils.roundDecimal(monthEntries.sumOf { it.totalPrice }, 2),
                averageDaysBetweenInMonth = computeMean(monthIntervals.map { it.daysBetween }),
                intervalsEndingInMonthCount = monthIntervals.size,
                entryIds = monthEntries.map { it.id }
            )
        }.sortedBy { it.monthStartMs }
    }

    private fun buildNextWindowForecast(
        intervals: List<RefuelIntervalRecord>,
        anchorLastRefuelTimestampMs: Long?,
        periodLabel: String
    ): NextRefuelWindowForecast {
        val count = intervals.size
        if (anchorLastRefuelTimestampMs == null || count < MIN_INTERVALS_FOR_FORECAST) {
            val detail = when (count) {
                0 -> "Sem intervalos válidos no período ($periodLabel). São necessários ao menos $MIN_INTERVALS_FOR_FORECAST intervalos válidos para estimar uma janela provável."
                1 -> "Apenas 1 intervalo válido no período ($periodLabel). São necessários ao menos $MIN_INTERVALS_FOR_FORECAST intervalos válidos para estimar uma janela provável."
                else -> "Apenas $count intervalos válidos no período ($periodLabel). São necessários ao menos $MIN_INTERVALS_FOR_FORECAST intervalos válidos para estimar uma janela com confiança."
            }
            return NextRefuelWindowForecast(
                isAvailable = false,
                confidence = RefuelForecastConfidence.INSUFFICIENT,
                intervalsUsedCount = count,
                anchorLastRefuelTimestampMs = anchorLastRefuelTimestampMs,
                summaryMessage = detail
            )
        }

        val allDays = intervals.map { it.daysBetween }
        val overallMedian = computeMedian(allDays) ?: 0.0
        val recentSlice = allDays.takeLast(minOf(6, allDays.size))
        val recentMedian = computeMedian(recentSlice) ?: overallMedian

        // Considera preferencialmente a cadência recente sem descartar o histórico relevante
        val weightedCenterDays = if (allDays.size >= 4) {
            FuelCalculationUtils.roundDecimal(recentMedian * 0.65 + overallMedian * 0.35, 2)
        } else {
            overallMedian
        }

        if (weightedCenterDays <= 0.0) {
            return NextRefuelWindowForecast(
                isAvailable = false,
                confidence = RefuelForecastConfidence.INSUFFICIENT,
                intervalsUsedCount = count,
                anchorLastRefuelTimestampMs = anchorLastRefuelTimestampMs,
                summaryMessage = "Os registros disponíveis ocorreram no mesmo dia (intervalo mediano zero), sem cadência histórica suficiente para projetar uma janela."
            )
        }

        val mean = computeMean(allDays) ?: weightedCenterDays
        val stdDev = computePopulationStdDev(allDays) ?: 0.0
        val cv = if (mean > 0.0) FuelCalculationUtils.roundDecimal(stdDev / mean, 3) else Double.POSITIVE_INFINITY

        val mad = computeMedian(allDays.map { abs(it - overallMedian) }) ?: 0.0
        val (q1, q3) = computeQuartiles(allDays)
        val halfIqr = (q3 - q1) / 2.0
        val spreadDays = maxOf(mad, halfIqr)
        val relativeSpread = if (overallMedian > 0.0) spreadDays / overallMedian else Double.POSITIVE_INFINITY

        val confidence = when {
            count in 3..5 -> {
                if (cv <= 0.45 && relativeSpread <= 0.50) {
                    RefuelForecastConfidence.MODERATE
                } else {
                    RefuelForecastConfidence.LOW
                }
            }
            else -> { // count > 5
                when {
                    cv <= 0.25 && relativeSpread <= 0.30 -> RefuelForecastConfidence.HIGH
                    cv <= 0.50 && relativeSpread <= 0.55 -> RefuelForecastConfidence.MODERATE
                    else -> RefuelForecastConfidence.LOW
                }
            }
        }

        // Constrói janela estatística com margem baseada na dispersão observada (mínimo ±1 dia)
        val maxReasonableHalfWidth = maxOf(weightedCenterDays * 0.65, 2.0)
        val halfWidthDays = FuelCalculationUtils.roundDecimal(
            maxOf(spreadDays, 1.0).coerceAtMost(maxReasonableHalfWidth),
            2
        )

        val startOffsetDays = (weightedCenterDays - halfWidthDays).coerceAtLeast(1.0)
        val centerOffsetDays = weightedCenterDays.coerceAtLeast(1.0)
        val endOffsetDays = (weightedCenterDays + halfWidthDays).coerceAtLeast(centerOffsetDays + 1.0)

        val startMs = anchorLastRefuelTimestampMs + (startOffsetDays * DAY_MS).roundToLong()
        val centerMs = anchorLastRefuelTimestampMs + (centerOffsetDays * DAY_MS).roundToLong()
        val endMs = anchorLastRefuelTimestampMs + (endOffsetDays * DAY_MS).roundToLong()

        val summaryMessage = when (confidence) {
            RefuelForecastConfidence.HIGH ->
                "Padrão consistente em $count intervalos válidos (cadência central de ${FuelCalculationUtils.roundDecimal(weightedCenterDays, 1)} dias)."
            RefuelForecastConfidence.MODERATE ->
                "Padrão moderado observado em $count intervalos válidos (cadência central de ${FuelCalculationUtils.roundDecimal(weightedCenterDays, 1)} dias)."
            RefuelForecastConfidence.LOW ->
                "Alta variabilidade nos $count intervalos analisados; janela ampliada apenas como referência estatística."
            RefuelForecastConfidence.INSUFFICIENT ->
                "Histórico insuficiente para estimativa estatística."
        }

        return NextRefuelWindowForecast(
            isAvailable = true,
            confidence = confidence,
            intervalsUsedCount = count,
            anchorLastRefuelTimestampMs = anchorLastRefuelTimestampMs,
            estimatedCenterDays = weightedCenterDays,
            windowHalfWidthDays = halfWidthDays,
            estimatedStartDateMs = startMs,
            estimatedCenterDateMs = centerMs,
            estimatedEndDateMs = endMs,
            dispersionCoefficient = if (cv.isFinite()) cv else null,
            summaryMessage = summaryMessage
        )
    }

    internal fun computeMean(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        return FuelCalculationUtils.roundDecimal(values.sum() / values.size.toDouble(), 2)
    }

    internal fun computeMedian(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val sorted = values.sorted()
        val mid = sorted.size / 2
        val raw = if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
        return FuelCalculationUtils.roundDecimal(raw, 2)
    }

    internal fun computePopulationStdDev(values: List<Double>): Double? {
        if (values.isEmpty()) return null
        val mean = values.sum() / values.size.toDouble()
        val variance = values.sumOf { (it - mean) * (it - mean) } / values.size.toDouble()
        return FuelCalculationUtils.roundDecimal(sqrt(variance.coerceAtLeast(0.0)), 2)
    }

    private fun computeQuartiles(values: List<Double>): Pair<Double, Double> {
        if (values.isEmpty()) return 0.0 to 0.0
        val sorted = values.sorted()
        if (sorted.size == 1) return sorted[0] to sorted[0]
        val mid = sorted.size / 2
        val lowerHalf = sorted.subList(0, mid)
        val upperHalf = if (sorted.size % 2 == 0) {
            sorted.subList(mid, sorted.size)
        } else {
            sorted.subList(mid + 1, sorted.size)
        }
        val q1 = computeMedian(lowerHalf) ?: sorted.first()
        val q3 = computeMedian(upperHalf) ?: sorted.last()
        return q1 to q3
    }

    private fun deduplicateByIdentity(entries: List<FuelEntryEntity>): Pair<List<FuelEntryEntity>, Int> {
        val seenIds = HashSet<Long>()
        val seenUuids = HashSet<String>()
        val result = ArrayList<FuelEntryEntity>(entries.size)
        var duplicates = 0
        for (entry in entries) {
            val added = when {
                entry.id > 0L -> seenIds.add(entry.id)
                entry.syncUuid.isNotBlank() -> seenUuids.add(entry.syncUuid)
                else -> true
            }
            if (added) {
                result.add(entry)
            } else {
                duplicates++
            }
        }
        return result to duplicates
    }
}
