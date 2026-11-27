package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

enum class FuelFamily(
    val displayName: String,
    val filterToken: String
) {
    GASOLINA("Gasolina", "FAMILY:GASOLINA"),
    ETANOL("Etanol", "FAMILY:ETANOL"),
    DIESEL("Diesel", "FAMILY:DIESEL"),
    GNV("GNV", "FAMILY:GNV"),
    OUTROS("Outros", "FAMILY:OUTROS")
}

enum class FuelSubtype(
    val family: FuelFamily,
    val displayName: String,
    val filterToken: String
) {
    GASOLINA_COMUM(FuelFamily.GASOLINA, FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.GASOLINA_COMUM),
    GASOLINA_ADITIVADA(FuelFamily.GASOLINA, FuelTypeCatalog.GASOLINA_ADITIVADA, FuelTypeCatalog.GASOLINA_ADITIVADA),
    ETANOL(FuelFamily.ETANOL, FuelTypeCatalog.ETANOL, FuelTypeCatalog.ETANOL),
    DIESEL_S10(FuelFamily.DIESEL, FuelTypeCatalog.DIESEL_S10, FuelTypeCatalog.DIESEL_S10),
    DIESEL_S500(FuelFamily.DIESEL, FuelTypeCatalog.DIESEL_S500, FuelTypeCatalog.DIESEL_S500),
    GNV(FuelFamily.GNV, FuelTypeCatalog.GNV, FuelTypeCatalog.GNV),
    OUTROS(FuelFamily.OUTROS, FuelTypeCatalog.OUTROS, FuelTypeCatalog.OUTROS)
}

data class FuelSubtypeRefuelStats(
    val subtype: FuelSubtype,
    val family: FuelFamily,
    val displayName: String,
    val filterToken: String,
    val refuelCount: Int = 0,
    val fullTankCount: Int = 0,
    val partialCount: Int = 0,
    val closedConsumptionCyclesCount: Int? = 0,
    val totalLiters: Double = 0.0,
    val totalSpent: Double = 0.0,
    val shareOfTotalRefuelsPercent: Double = 0.0,
    val customFuelLabels: List<String> = emptyList()
)

data class FuelFamilyRefuelStats(
    val family: FuelFamily,
    val displayName: String,
    val filterToken: String,
    val refuelCount: Int = 0,
    val fullTankCount: Int = 0,
    val partialCount: Int = 0,
    val closedConsumptionCyclesCount: Int? = 0,
    val totalLiters: Double = 0.0,
    val totalSpent: Double = 0.0,
    val shareOfTotalRefuelsPercent: Double = 0.0,
    val subtypes: List<FuelSubtypeRefuelStats> = emptyList()
)

data class FuelRefuelStatsReport(
    val periodLabel: String = FuelPeriodFilter.ALL.label,
    val periodStartMs: Long? = null,
    val periodEndMs: Long? = null,
    val totalRefuelsCount: Int = 0,
    val fullTankRefuelsCount: Int = 0,
    val partialRefuelsCount: Int = 0,
    val totalLiters: Double = 0.0,
    val totalSpent: Double = 0.0,
    val closedConsumptionCyclesCount: Int? = 0,
    val mixedFuelClosedCyclesCount: Int = 0,
    val deletedEntriesExcludedCount: Int = 0,
    val invalidEntriesExcludedCount: Int = 0,
    val hasConsumptionCycleData: Boolean = true,
    val families: List<FuelFamilyRefuelStats> = emptyList(),
    val subtypes: List<FuelSubtypeRefuelStats> = emptyList()
) {
    val activeFamilies: List<FuelFamilyRefuelStats>
        get() = families.filter { it.refuelCount > 0 }

    val activeSubtypes: List<FuelSubtypeRefuelStats>
        get() = subtypes.filter { it.refuelCount > 0 }

    fun familyStats(family: FuelFamily): FuelFamilyRefuelStats? =
        families.firstOrNull { it.family == family }

    fun subtypeStats(subtype: FuelSubtype): FuelSubtypeRefuelStats? =
        subtypes.firstOrNull { it.subtype == subtype }
}

/**
 * Motor puro e determinístico para consolidação de estatísticas de abastecimentos por
 * combustível específico e por família de combustível (AUTOVEX 2.0 — Etapa 2-E).
 *
 * Regras rigorosas:
 * - Considera exclusivamente registros válidos com deletedAt == null.
 * - Inclui abastecimentos completos e parciais nas contagens, litros e gastos.
 * - Nunca converte abastecimentos parciais em ciclos fechados de consumo.
 * - Nunca calcula consumo médio (km/L) a partir de abastecimentos isolados.
 * - Mantém ciclos fechados separados das contagens de abastecimento, delegando
 *   exclusivamente a FuelCalculationUtils.analyzeConsumptionCycles().
 * - Trata categorias desconhecidas sob OUTROS e exclui categorias/valores inválidos
 *   sem fabricar resultados nem classificar registros vazios como Gasolina Comum.
 */
object FuelRefuelStatsEngine {

    const val FILTER_ALL = "TODOS"

    private val invalidCategoryTokens = setOf(
        "1.0 flex",
        "flex",
        "1.0",
        "1.4",
        "1.6",
        "2.0",
        "n/a",
        "null",
        "undefined",
        "invalido",
        "invalid"
    )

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

    private fun normalizeToken(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed.lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return decomposed.replace(Regex("[\\s_-]+"), " ").trim()
    }

    /**
     * Classifica o tipo de combustível informado em um subtipo canônico.
     * Retorna null para categorias vazias ou tecnicamente inválidas (ex.: "", "1.0 Flex"),
     * sem jamais fabricar "Gasolina Comum".
     * Categorias desconhecidas válidas (ex.: "Biodiesel B20", "Gasolina Podium") são
     * agrupadas de forma segura em FuelSubtype.OUTROS.
     */
    fun classifyFuelType(rawFuelType: String?): FuelSubtype? {
        val normalized = normalizeToken(rawFuelType)
        if (normalized.isEmpty() || invalidCategoryTokens.contains(normalized)) {
            return null
        }

        return when (normalized) {
            "gasolina comum" -> FuelSubtype.GASOLINA_COMUM
            "gasolina aditivada" -> FuelSubtype.GASOLINA_ADITIVADA
            "etanol" -> FuelSubtype.ETANOL
            "diesel s10", "diesel s 10" -> FuelSubtype.DIESEL_S10
            "diesel s500", "diesel s 500" -> FuelSubtype.DIESEL_S500
            "gnv" -> FuelSubtype.GNV
            "outros" -> FuelSubtype.OUTROS
            else -> FuelSubtype.OUTROS
        }
    }

    fun resolveFamilyFilter(filterToken: String?): FuelFamily? {
        val raw = filterToken?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (raw.startsWith("FAMILY:", ignoreCase = true)) {
            val code = raw.substringAfter(":").trim().uppercase(Locale.ROOT)
            return FuelFamily.entries.firstOrNull { it.name == code }
        }
        return when (normalizeToken(raw)) {
            "familia gasolina", "gasolina" -> FuelFamily.GASOLINA
            "familia etanol" -> FuelFamily.ETANOL
            "familia diesel", "diesel" -> FuelFamily.DIESEL
            "familia gnv" -> FuelFamily.GNV
            "familia outros" -> FuelFamily.OUTROS
            else -> null
        }
    }

    fun resolveSubtypeFilter(filterToken: String?): FuelSubtype? {
        val raw = filterToken?.trim().orEmpty()
        if (raw.isEmpty() || raw.startsWith("FAMILY:", ignoreCase = true)) return null
        val normalized = normalizeToken(raw)
        return when (normalized) {
            "gasolina comum" -> FuelSubtype.GASOLINA_COMUM
            "gasolina aditivada" -> FuelSubtype.GASOLINA_ADITIVADA
            "etanol" -> FuelSubtype.ETANOL
            "diesel s10", "diesel s 10" -> FuelSubtype.DIESEL_S10
            "diesel s500", "diesel s 500" -> FuelSubtype.DIESEL_S500
            "gnv" -> FuelSubtype.GNV
            "outros" -> FuelSubtype.OUTROS
            else -> null
        }
    }

    fun isAllFilter(filterToken: String?): Boolean {
        val normalized = normalizeToken(filterToken)
        return normalized.isEmpty() || normalized == "todos" || normalized == "all"
    }

    fun filterLabelForDisplay(fuelFilter: String?): String {
        if (isAllFilter(fuelFilter)) return "Todos"
        val family = resolveFamilyFilter(fuelFilter)
        if (family != null) {
            return when (family) {
                FuelFamily.GASOLINA -> "Família Gasolina"
                FuelFamily.DIESEL -> "Família Diesel"
                FuelFamily.ETANOL -> "Etanol"
                FuelFamily.GNV -> "GNV"
                FuelFamily.OUTROS -> "Outros"
            }
        }
        val subtype = resolveSubtypeFilter(fuelFilter)
        if (subtype != null) return subtype.displayName
        return fuelFilter?.trim().orEmpty().ifEmpty { "Todos" }
    }

    fun isEntryStructurallyValid(entry: FuelEntryEntity): Boolean {
        if (entry.deletedAt != null) return false
        if (classifyFuelType(entry.fuelType) == null) return false
        if (!entry.liters.isFinite() || entry.liters <= 0.0) return false
        if (!entry.totalPrice.isFinite() || entry.totalPrice < 0.0) return false
        return true
    }

    /**
     * Avalia se um registro corresponde ao filtro de combustível (família ou subtipo),
     * sempre exigindo deletedAt == null. Não fabrica correspondências para filtros inválidos.
     */
    fun matchesFuelFilter(entry: FuelEntryEntity, fuelFilter: String?): Boolean {
        if (entry.deletedAt != null) return false
        if (isAllFilter(fuelFilter)) return true

        val entrySubtype = classifyFuelType(entry.fuelType) ?: return false

        val familyFilter = resolveFamilyFilter(fuelFilter)
        if (familyFilter != null) {
            return entrySubtype.family == familyFilter
        }

        val subtypeFilter = resolveSubtypeFilter(fuelFilter)
        if (subtypeFilter != null) {
            return entrySubtype == subtypeFilter
        }

        // Filtro textual específico para subtipo customizado registrado sob OUTROS
        val normalizedFilter = normalizeToken(fuelFilter)
        if (normalizedFilter.isEmpty() || invalidCategoryTokens.contains(normalizedFilter)) {
            return false
        }
        return normalizeToken(entry.fuelType) == normalizedFilter
    }

    fun resolveFuelPeriodBounds(
        period: FuelPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Long?, Long?> {
        if (customStartMs != null || customEndMs != null) {
            val start = customStartMs?.let { s -> customEndMs?.let { e -> minOf(s, e) } ?: s }
            val end = customEndMs?.let { e -> customStartMs?.let { s -> maxOf(s, e) } ?: e }
            return start to end
        }
        if (period == FuelPeriodFilter.ALL) return null to null

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)

        val startMs = when (period) {
            FuelPeriodFilter.THIS_MONTH -> Calendar.getInstance().apply {
                set(year, month, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            FuelPeriodFilter.LAST_30_DAYS -> nowMs - (30L * 24L * 60L * 60L * 1000L)
            FuelPeriodFilter.LAST_90_DAYS -> nowMs - (90L * 24L * 60L * 60L * 1000L)
            FuelPeriodFilter.THIS_YEAR -> Calendar.getInstance().apply {
                set(year, Calendar.JANUARY, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            FuelPeriodFilter.ALL -> return null to null
        }
        return startMs to null
    }

    fun mapChartPeriodToFuelPeriod(period: ChartPeriodFilter): FuelPeriodFilter {
        return when (period) {
            ChartPeriodFilter.LAST_7_DAYS -> FuelPeriodFilter.LAST_30_DAYS
            ChartPeriodFilter.LAST_30_DAYS -> FuelPeriodFilter.LAST_30_DAYS
            ChartPeriodFilter.LAST_90_DAYS -> FuelPeriodFilter.LAST_90_DAYS
            ChartPeriodFilter.CURRENT_YEAR -> FuelPeriodFilter.THIS_YEAR
            ChartPeriodFilter.CUSTOM -> FuelPeriodFilter.ALL
        }
    }

    /**
     * Filtra a lista de abastecimentos para exibição no histórico respeitando
     * deletedAt == null, período selecionado e filtro por família ou subtipo.
     */
    fun filterEntries(
        entries: List<FuelEntryEntity>,
        fuelFilter: String? = FILTER_ALL,
        periodFilter: FuelPeriodFilter = FuelPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ): List<FuelEntryEntity> {
        val (startMs, endMs) = resolveFuelPeriodBounds(
            period = periodFilter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )
        return deduplicateByIdentity(entries.filter { it.deletedAt == null })
            .filter { entry ->
                (startMs == null || entry.timestamp >= startMs) &&
                    (endMs == null || entry.timestamp <= endMs) &&
                    matchesFuelFilter(entry, fuelFilter)
            }
    }

    fun consolidateForChartPeriod(
        entries: List<FuelEntryEntity>,
        chartPeriod: ChartPeriodFilter,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        nowMs: Long = System.currentTimeMillis(),
        precomputedCompletedCycles: List<FuelConsumptionCycle>? = null,
        includeConsumptionCycles: Boolean = true
    ): FuelRefuelStatsReport {
        val dateRange = ChartsDomainUtils.resolveDateRange(
            filter = chartPeriod,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            nowMs = nowMs
        )
        return consolidate(
            entries = entries,
            periodLabel = chartPeriod.label,
            rangeStartMs = dateRange.startMs,
            rangeEndMs = dateRange.endMs,
            precomputedCompletedCycles = precomputedCompletedCycles,
            includeConsumptionCycles = includeConsumptionCycles
        )
    }

    fun consolidateForFuelPeriod(
        entries: List<FuelEntryEntity>,
        periodFilter: FuelPeriodFilter = FuelPeriodFilter.ALL,
        customStartMs: Long? = null,
        customEndMs: Long? = null,
        customPeriodLabel: String? = null,
        nowMs: Long = System.currentTimeMillis(),
        precomputedCompletedCycles: List<FuelConsumptionCycle>? = null,
        includeConsumptionCycles: Boolean = true
    ): FuelRefuelStatsReport {
        val (startMs, endMs) = resolveFuelPeriodBounds(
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
        return consolidate(
            entries = entries,
            periodLabel = effectiveLabel,
            rangeStartMs = startMs,
            rangeEndMs = endMs,
            precomputedCompletedCycles = precomputedCompletedCycles,
            includeConsumptionCycles = includeConsumptionCycles
        )
    }

    /**
     * Consolida as estatísticas de abastecimentos por família e por subtipo específico
     * para o intervalo temporal informado (ou todo o histórico se rangeStartMs/rangeEndMs forem null).
     */
    fun consolidate(
        entries: List<FuelEntryEntity>,
        periodLabel: String = FuelPeriodFilter.ALL.label,
        rangeStartMs: Long? = null,
        rangeEndMs: Long? = null,
        precomputedCompletedCycles: List<FuelConsumptionCycle>? = null,
        includeConsumptionCycles: Boolean = true
    ): FuelRefuelStatsReport {
        val deletedExcludedCount = entries.count { it.deletedAt != null }
        val nonDeletedEntries = deduplicateByIdentity(entries.filter { it.deletedAt == null })

        // Filtra pelo recorte temporal primeiro para contagem de inválidos dentro do período
        val periodNonDeleted = nonDeletedEntries.filter { entry ->
            (rangeStartMs == null || entry.timestamp >= rangeStartMs) &&
                (rangeEndMs == null || entry.timestamp <= rangeEndMs)
        }

        val validInPeriod = mutableListOf<Pair<FuelEntryEntity, FuelSubtype>>()
        var invalidExcludedCount = 0
        for (entry in periodNonDeleted) {
            val subtype = classifyFuelType(entry.fuelType)
            val validNumbers = entry.liters.isFinite() && entry.liters > 0.0 &&
                entry.totalPrice.isFinite() && entry.totalPrice >= 0.0
            if (subtype != null && validNumbers) {
                validInPeriod.add(entry to subtype)
            } else {
                invalidExcludedCount++
            }
        }

        // Ciclos fechados obedecem EXCLUSIVAMENTE às regras existentes de FuelCalculationUtils.analyzeConsumptionCycles()
        val allValidNonDeleted = nonDeletedEntries.filter { isEntryStructurallyValid(it) }
        val resolvedCompletedCycles: List<FuelConsumptionCycle>? = if (!includeConsumptionCycles) {
            null
        } else {
            val sourceCycles = precomputedCompletedCycles
                ?: FuelCalculationUtils.analyzeConsumptionCycles(allValidNonDeleted).completedCycles
            sourceCycles.filter { cycle ->
                val cycleEntries = listOf(cycle.startEntry) + cycle.partialEntries + listOf(cycle.endEntry)
                val allActive = cycleEntries.all { it.deletedAt == null }
                val inPeriod = (rangeStartMs == null || cycle.endEntry.timestamp >= rangeStartMs) &&
                    (rangeEndMs == null || cycle.endEntry.timestamp <= rangeEndMs)
                allActive && inPeriod
            }
        }

        val subtypeCycleCounts = mutableMapOf<FuelSubtype, Int>()
        val familyCycleCounts = mutableMapOf<FuelFamily, Int>()
        var mixedFuelCyclesCount = 0

        resolvedCompletedCycles?.forEach { cycle ->
            val cycleEntries = listOf(cycle.startEntry) + cycle.partialEntries + listOf(cycle.endEntry)
            val classifiedSubtypes = cycleEntries.map { classifyFuelType(it.fuelType) }
            if (classifiedSubtypes.any { it == null }) {
                mixedFuelCyclesCount++
            } else {
                val uniqueSubtypes = classifiedSubtypes.filterNotNull().toSet()
                val uniqueFamilies = uniqueSubtypes.map { it.family }.toSet()
                if (uniqueSubtypes.size == 1) {
                    val onlySubtype = uniqueSubtypes.first()
                    subtypeCycleCounts[onlySubtype] = (subtypeCycleCounts[onlySubtype] ?: 0) + 1
                }
                if (uniqueFamilies.size == 1) {
                    val onlyFamily = uniqueFamilies.first()
                    familyCycleCounts[onlyFamily] = (familyCycleCounts[onlyFamily] ?: 0) + 1
                } else {
                    mixedFuelCyclesCount++
                }
            }
        }

        val totalRefuels = validInPeriod.size
        val totalFull = validInPeriod.count { it.first.isFullTank }
        val totalPartial = totalRefuels - totalFull
        val totalLiters = FuelCalculationUtils.roundDecimal(validInPeriod.sumOf { it.first.liters }, 2)
        val totalSpent = FuelCalculationUtils.roundDecimal(validInPeriod.sumOf { it.first.totalPrice }, 2)

        val entriesBySubtype = validInPeriod.groupBy({ it.second }, { it.first })

        val allSubtypeStats = mutableListOf<FuelSubtypeRefuelStats>()
        val familyStatsList = orderedFamilies.map { family ->
            val familySubtypes = subtypesByFamily[family].orEmpty()
            val subtypeModels = familySubtypes.map { subtype ->
                val bucket = entriesBySubtype[subtype].orEmpty()
                val count = bucket.size
                val fullCount = bucket.count { it.isFullTank }
                val partialCount = count - fullCount
                val liters = FuelCalculationUtils.roundDecimal(bucket.sumOf { it.liters }, 2)
                val spent = FuelCalculationUtils.roundDecimal(bucket.sumOf { it.totalPrice }, 2)
                val sharePct = if (totalRefuels > 0) {
                    FuelCalculationUtils.roundDecimal((count.toDouble() / totalRefuels.toDouble()) * 100.0, 1)
                } else {
                    0.0
                }
                val customLabels = if (subtype == FuelSubtype.OUTROS) {
                    bucket.map { it.fuelType.trim() }
                        .filter { it.isNotEmpty() && !it.equals(FuelTypeCatalog.OUTROS, ignoreCase = true) }
                        .distinctBy { normalizeToken(it) }
                } else {
                    emptyList()
                }
                val closedCycles = if (resolvedCompletedCycles != null) {
                    subtypeCycleCounts[subtype] ?: 0
                } else {
                    null
                }
                val model = FuelSubtypeRefuelStats(
                    subtype = subtype,
                    family = family,
                    displayName = subtype.displayName,
                    filterToken = subtype.filterToken,
                    refuelCount = count,
                    fullTankCount = fullCount,
                    partialCount = partialCount,
                    closedConsumptionCyclesCount = closedCycles,
                    totalLiters = liters,
                    totalSpent = spent,
                    shareOfTotalRefuelsPercent = sharePct,
                    customFuelLabels = customLabels
                )
                allSubtypeStats.add(model)
                model
            }

            val familyCount = subtypeModels.sumOf { it.refuelCount }
            val familyFull = subtypeModels.sumOf { it.fullTankCount }
            val familyPartial = subtypeModels.sumOf { it.partialCount }
            val familyLiters = FuelCalculationUtils.roundDecimal(
                familySubtypes.flatMap { entriesBySubtype[it].orEmpty() }.sumOf { it.liters },
                2
            )
            val familySpent = FuelCalculationUtils.roundDecimal(
                familySubtypes.flatMap { entriesBySubtype[it].orEmpty() }.sumOf { it.totalPrice },
                2
            )
            val familyShare = if (totalRefuels > 0) {
                FuelCalculationUtils.roundDecimal((familyCount.toDouble() / totalRefuels.toDouble()) * 100.0, 1)
            } else {
                0.0
            }
            val familyClosedCycles = if (resolvedCompletedCycles != null) {
                familyCycleCounts[family] ?: 0
            } else {
                null
            }

            FuelFamilyRefuelStats(
                family = family,
                displayName = family.displayName,
                filterToken = family.filterToken,
                refuelCount = familyCount,
                fullTankCount = familyFull,
                partialCount = familyPartial,
                closedConsumptionCyclesCount = familyClosedCycles,
                totalLiters = familyLiters,
                totalSpent = familySpent,
                shareOfTotalRefuelsPercent = familyShare,
                subtypes = subtypeModels
            )
        }

        return FuelRefuelStatsReport(
            periodLabel = periodLabel,
            periodStartMs = rangeStartMs,
            periodEndMs = rangeEndMs,
            totalRefuelsCount = totalRefuels,
            fullTankRefuelsCount = totalFull,
            partialRefuelsCount = totalPartial,
            totalLiters = totalLiters,
            totalSpent = totalSpent,
            closedConsumptionCyclesCount = resolvedCompletedCycles?.size,
            mixedFuelClosedCyclesCount = mixedFuelCyclesCount,
            deletedEntriesExcludedCount = deletedExcludedCount,
            invalidEntriesExcludedCount = invalidExcludedCount,
            hasConsumptionCycleData = resolvedCompletedCycles != null,
            families = familyStatsList,
            subtypes = allSubtypeStats
        )
    }

    private fun deduplicateByIdentity(entries: List<FuelEntryEntity>): List<FuelEntryEntity> {
        val seenIds = HashSet<Long>()
        val seenUuids = HashSet<String>()
        val result = ArrayList<FuelEntryEntity>(entries.size)
        for (entry in entries) {
            if (entry.id > 0L) {
                if (seenIds.add(entry.id)) {
                    result.add(entry)
                }
            } else if (entry.syncUuid.isNotBlank()) {
                if (seenUuids.add(entry.syncUuid)) {
                    result.add(entry)
                }
            } else {
                result.add(entry)
            }
        }
        return result
    }
}
