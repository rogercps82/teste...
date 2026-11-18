package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class ChartPeriodFilter(val label: String) {
    LAST_7_DAYS("Últimos 7 dias"),
    LAST_30_DAYS("Últimos 30 dias"),
    LAST_90_DAYS("Últimos 90 dias"),
    CURRENT_YEAR("Ano atual"),
    CUSTOM("Período personalizado")
}

data class ChartDateRange(
    val startMs: Long,
    val endMs: Long
)

data class ChartDataPoint(
    val timestamp: Long,
    val label: String,
    val value: Double,
    val secondaryLabel: String = ""
)

data class MonthlySpendComparisonPoint(
    val monthKey: String,
    val label: String,
    val fuelSpent: Double,
    val maintenanceSpent: Double
)

data class CockpitMiniChartsData(
    val monthFuelSpentSeries: List<Double> = emptyList(),
    val monthFuelLitersSeries: List<Double> = emptyList(),
    val accumulatedSpentSeries: List<Double> = emptyList(),
    val consumptionKmLSeries: List<Double> = emptyList(),
    val costPerKmSeries: List<Double> = emptyList(),
    val pricePerLiterSeries: List<Double> = emptyList(),
    val maintenanceSpendSeries: List<Double> = emptyList(),
    val odometerSeries: List<Double> = emptyList()
)

data class ChartsDashboardReport(
    val filter: ChartPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
    val dateRange: ChartDateRange = ChartDateRange(0L, 0L),
    val fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val stationFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
    val consumptionKmLPoints: List<ChartDataPoint> = emptyList(),
    val fuelSpendPoints: List<ChartDataPoint> = emptyList(),
    val pricePerLiterPoints: List<ChartDataPoint> = emptyList(),
    val costPerKmPoints: List<ChartDataPoint> = emptyList(),
    val monthlyComparisonPoints: List<MonthlySpendComparisonPoint> = emptyList(),
    val maintenanceSpendPoints: List<ChartDataPoint> = emptyList(),
    val periodTotalFuelSpent: Double = 0.0,
    val periodTotalLiters: Double = 0.0,
    val periodRealKmL: Double? = null,
    val periodAvgPricePerLiter: Double? = null,
    val periodAvgCostPerKm: Double? = null,
    val periodTotalMaintenanceSpent: Double = 0.0,
    val periodCompletedCyclesCount: Int = 0,
    val excludedMixedFuelCyclesCount: Int = 0,
    val excludedMixedStationCyclesCount: Int = 0
)

/**
 * Utilitários puros e determinísticos para construção das séries de gráficos do AUTOVEX 2.0.
 * Regras rigorosas:
 * - Nunca fabrica pontos fictícios quando não há registros ou ciclos fechados.
 * - Consumo real (km/L) e custo por km nos gráficos consideram apenas ciclos concluídos (nunca parciais abertos).
 * - Preserva 100% compatibilidade com filtros combinados (Período + Combustível + Posto).
 */
object ChartsDomainUtils {

    private val localeBr = Locale.forLanguageTag("pt-BR")

    fun resolveDateRange(
        filter: ChartPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): ChartDateRange {
        return when (filter) {
            ChartPeriodFilter.LAST_7_DAYS -> {
                val start = startOfDay(nowMs - 6L * 24L * 60L * 60L * 1000L)
                ChartDateRange(start, endOfDay(nowMs))
            }
            ChartPeriodFilter.LAST_30_DAYS -> {
                val start = startOfDay(nowMs - 29L * 24L * 60L * 60L * 1000L)
                ChartDateRange(start, endOfDay(nowMs))
            }
            ChartPeriodFilter.LAST_90_DAYS -> {
                val start = startOfDay(nowMs - 89L * 24L * 60L * 60L * 1000L)
                ChartDateRange(start, endOfDay(nowMs))
            }
            ChartPeriodFilter.CURRENT_YEAR -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = nowMs
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                ChartDateRange(cal.timeInMillis, endOfDay(nowMs))
            }
            ChartPeriodFilter.CUSTOM -> {
                val rawStart = customStartMs ?: (nowMs - 29L * 24L * 60L * 60L * 1000L)
                val rawEnd = customEndMs ?: nowMs
                val minTs = minOf(rawStart, rawEnd)
                val maxTs = maxOf(rawStart, rawEnd)
                ChartDateRange(startOfDay(minTs), endOfDay(maxTs))
            }
        }
    }

    fun startOfDay(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun endOfDay(timestampMs: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = timestampMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
    }

    fun buildCockpitMiniCharts(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): CockpitMiniChartsData {
        val sortedFuel = fuelEntries.sortedWith(
            compareBy<FuelEntryEntity>({ it.timestamp }, { it.odometer }, { it.id })
        )
        val sortedMaintenance = maintenanceEntries.sortedBy { it.timestamp }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthStartMs = cal.timeInMillis
        val monthFuel = sortedFuel.filter { it.timestamp >= monthStartMs }

        val monthFuelSpentSeries = monthFuel.map { it.totalPrice }
        val monthFuelLitersSeries = monthFuel.map { it.liters }

        val financialEvents = buildList {
            sortedFuel.forEach { add(it.timestamp to it.totalPrice) }
            sortedMaintenance.forEach { add(it.timestamp to it.cost) }
        }.sortedBy { it.first }

        var runningTotal = 0.0
        val accumulatedSpentSeries = financialEvents.map { (_, amount) ->
            runningTotal += amount
            runningTotal
        }

        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val completedCycles = fullAnalysis.completedCycles.sortedBy { it.endEntry.timestamp }

        val consumptionKmLSeries = completedCycles.map { it.kmPerLiter }
        val costPerKmSeries = completedCycles.map { it.costPerKm }
        val pricePerLiterSeries = sortedFuel.map { it.pricePerLiter }
        val maintenanceSpendSeries = sortedMaintenance.map { it.cost }
        val odometerSeries = fuelEntries
            .sortedWith(compareBy<FuelEntryEntity>({ it.odometer }, { it.timestamp }, { it.id }))
            .map { it.odometer }

        return CockpitMiniChartsData(
            monthFuelSpentSeries = monthFuelSpentSeries,
            monthFuelLitersSeries = monthFuelLitersSeries,
            accumulatedSpentSeries = accumulatedSpentSeries,
            consumptionKmLSeries = consumptionKmLSeries,
            costPerKmSeries = costPerKmSeries,
            pricePerLiterSeries = pricePerLiterSeries,
            maintenanceSpendSeries = maintenanceSpendSeries,
            odometerSeries = odometerSeries
        )
    }

    fun buildChartsReport(
        fuelEntries: List<FuelEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity>,
        filter: ChartPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
        fuelFilter: String = ChartsAdvancedAnalytics.FILTER_ALL,
        stationFilter: String = ChartsAdvancedAnalytics.FILTER_ALL
    ): ChartsDashboardReport {
        val range = resolveDateRange(filter, customStartMs, customEndMs, nowMs)
        val dayLabelFormat = SimpleDateFormat("dd/MM", localeBr)
        val monthKeyFormat = SimpleDateFormat("yyyy-MM", localeBr)
        val monthLabelFormat = SimpleDateFormat("MMM/yy", localeBr)

        val isAllFuels = ChartsAdvancedAnalytics.isAllFilter(fuelFilter)
        val isAllStations = ChartsAdvancedAnalytics.isAllFilter(stationFilter)

        val periodFuel = fuelEntries
            .filter { entry ->
                entry.timestamp in range.startMs..range.endMs &&
                    (isAllFuels || ChartsAdvancedAnalytics.matchesFuel(entry.fuelType, fuelFilter)) &&
                    (isAllStations || ChartsAdvancedAnalytics.matchesStation(entry.gasStation, stationFilter))
            }
            .sortedWith(compareBy<FuelEntryEntity>({ it.timestamp }, { it.odometer }, { it.id }))

        val periodMaintenance = maintenanceEntries
            .filter { it.timestamp in range.startMs..range.endMs }
            .sortedWith(compareBy<MaintenanceEntryEntity>({ it.timestamp }, { it.id }))

        val fullAnalysis = FuelCalculationUtils.analyzeConsumptionCycles(fuelEntries)
        val cyclesInPeriod = fullAnalysis.completedCycles
            .filter { it.endEntry.timestamp in range.startMs..range.endMs }
            .sortedBy { it.endEntry.timestamp }

        var excludedMixedFuelCount = 0
        var excludedMixedStationCount = 0

        val periodCycles = cyclesInPeriod.filter { cycle ->
            val attr = ChartsAdvancedAnalytics.attributeCycle(cycle)
            val fuelPass = if (isAllFuels) {
                true
            } else if (attr.isMixedFuel) {
                if (attr.involvedFuelKeys.any { it.equals(ChartsAdvancedAnalytics.fuelKey(fuelFilter), ignoreCase = true) }) {
                    excludedMixedFuelCount++
                }
                false
            } else {
                attr.fuelKey.equals(ChartsAdvancedAnalytics.fuelKey(fuelFilter), ignoreCase = true)
            }

            val stationPass = if (isAllStations) {
                true
            } else if (attr.isMixedStations) {
                if (attr.involvedStationKeys.any { it.equals(ChartsAdvancedAnalytics.stationKey(stationFilter), ignoreCase = true) }) {
                    excludedMixedStationCount++
                }
                false
            } else {
                attr.stationKey.equals(ChartsAdvancedAnalytics.stationKey(stationFilter), ignoreCase = true)
            }

            fuelPass && stationPass
        }

        val consumptionKmLPoints = periodCycles.map { cycle ->
            ChartDataPoint(
                timestamp = cycle.endEntry.timestamp,
                label = dayLabelFormat.format(Date(cycle.endEntry.timestamp)),
                value = cycle.kmPerLiter,
                secondaryLabel = "Ciclo #${cycle.cycleNumber}"
            )
        }

        val costPerKmPoints = periodCycles.map { cycle ->
            ChartDataPoint(
                timestamp = cycle.endEntry.timestamp,
                label = dayLabelFormat.format(Date(cycle.endEntry.timestamp)),
                value = cycle.costPerKm,
                secondaryLabel = "Ciclo #${cycle.cycleNumber}"
            )
        }

        val fuelSpendPoints = periodFuel.map { entry ->
            ChartDataPoint(
                timestamp = entry.timestamp,
                label = dayLabelFormat.format(Date(entry.timestamp)),
                value = entry.totalPrice,
                secondaryLabel = entry.fuelType
            )
        }

        val pricePerLiterPoints = periodFuel.map { entry ->
            ChartDataPoint(
                timestamp = entry.timestamp,
                label = dayLabelFormat.format(Date(entry.timestamp)),
                value = entry.pricePerLiter,
                secondaryLabel = ChartsAdvancedAnalytics.normalizeStationName(entry.gasStation)
            )
        }

        val maintenanceSpendPoints = periodMaintenance.map { entry ->
            ChartDataPoint(
                timestamp = entry.timestamp,
                label = dayLabelFormat.format(Date(entry.timestamp)),
                value = entry.cost,
                secondaryLabel = entry.title
            )
        }

        // Agrupamento mensal (combustível filtrado vs manutenção no período)
        val monthlyBuckets = linkedMapOf<String, Pair<Double, Double>>()
        val monthlyLabels = mutableMapOf<String, String>()

        val allTimestamps = (periodFuel.map { it.timestamp } + periodMaintenance.map { it.timestamp }).sorted()
        allTimestamps.forEach { ts ->
            val date = Date(ts)
            val key = monthKeyFormat.format(date)
            if (!monthlyBuckets.containsKey(key)) {
                monthlyBuckets[key] = 0.0 to 0.0
                monthlyLabels[key] = monthLabelFormat.format(date)
            }
        }

        periodFuel.forEach { entry ->
            val key = monthKeyFormat.format(Date(entry.timestamp))
            val current = monthlyBuckets[key] ?: (0.0 to 0.0)
            monthlyBuckets[key] = (current.first + entry.totalPrice) to current.second
        }

        periodMaintenance.forEach { entry ->
            val key = monthKeyFormat.format(Date(entry.timestamp))
            val current = monthlyBuckets[key] ?: (0.0 to 0.0)
            monthlyBuckets[key] = current.first to (current.second + entry.cost)
        }

        val monthlyComparisonPoints = monthlyBuckets.entries
            .sortedBy { it.key }
            .map { (key, values) ->
                MonthlySpendComparisonPoint(
                    monthKey = key,
                    label = monthlyLabels[key] ?: key,
                    fuelSpent = values.first,
                    maintenanceSpent = values.second
                )
            }

        val totalFuelSpent = periodFuel.sumOf { it.totalPrice }
        val totalLiters = periodFuel.sumOf { it.liters }
        val avgPrice = if (totalLiters > 0.0) totalFuelSpent / totalLiters else null

        val cycleDistance = periodCycles.sumOf { it.distanceKm }
        val cycleLiters = periodCycles.sumOf { it.totalLiters }
        val cycleCost = periodCycles.sumOf { it.totalCost }

        val periodRealKmL = if (periodCycles.isNotEmpty() && cycleLiters > 0.0) {
            cycleDistance / cycleLiters
        } else {
            null
        }

        val periodAvgCostPerKm = if (periodCycles.isNotEmpty() && cycleDistance > 0.0 && cycleCost > 0.0) {
            cycleCost / cycleDistance
        } else {
            null
        }

        val totalMaintenanceSpent = periodMaintenance.sumOf { it.cost }

        return ChartsDashboardReport(
            filter = filter,
            dateRange = range,
            fuelFilter = fuelFilter,
            stationFilter = stationFilter,
            consumptionKmLPoints = consumptionKmLPoints,
            fuelSpendPoints = fuelSpendPoints,
            pricePerLiterPoints = pricePerLiterPoints,
            costPerKmPoints = costPerKmPoints,
            monthlyComparisonPoints = monthlyComparisonPoints,
            maintenanceSpendPoints = maintenanceSpendPoints,
            periodTotalFuelSpent = totalFuelSpent,
            periodTotalLiters = totalLiters,
            periodRealKmL = periodRealKmL,
            periodAvgPricePerLiter = avgPrice,
            periodAvgCostPerKm = periodAvgCostPerKm,
            periodTotalMaintenanceSpent = totalMaintenanceSpent,
            periodCompletedCyclesCount = periodCycles.size,
            excludedMixedFuelCyclesCount = excludedMixedFuelCount,
            excludedMixedStationCyclesCount = excludedMixedStationCount
        )
    }
}
