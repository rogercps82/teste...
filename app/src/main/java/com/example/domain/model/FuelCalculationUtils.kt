package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Calendar
import java.util.Locale

object FuelTypeCatalog {
    const val GASOLINA_COMUM = "Gasolina Comum"
    const val GASOLINA_ADITIVADA = "Gasolina Aditivada"
    const val ETANOL = "Etanol"
    const val DIESEL_S10 = "Diesel S10"
    const val DIESEL_S500 = "Diesel S500"
    const val GNV = "GNV"
    const val OUTROS = "Outros"

    val selectorOptions: List<String> = listOf(
        GASOLINA_COMUM,
        GASOLINA_ADITIVADA,
        ETANOL,
        DIESEL_S10,
        DIESEL_S500,
        GNV,
        OUTROS
    )

    private val invalidTechnicalSpecs = setOf("1.0 flex", "flex", "1.0", "1.4", "1.6", "2.0")

    fun isStandardPreset(fuelType: String): Boolean {
        val trimmed = fuelType.trim()
        return selectorOptions.any { !it.equals(OUTROS, ignoreCase = true) && it.equals(trimmed, ignoreCase = true) }
    }

    fun resolveFormDefault(vehicleFuelType: String?): String {
        val cleaned = vehicleFuelType?.trim().orEmpty()
        if (cleaned.isEmpty() || invalidTechnicalSpecs.contains(cleaned.lowercase())) {
            return GASOLINA_COMUM
        }
        val matched = selectorOptions.firstOrNull {
            !it.equals(OUTROS, ignoreCase = true) && it.equals(cleaned, ignoreCase = true)
        }
        if (matched != null) return matched
        if (cleaned.equals("Gasolina", ignoreCase = true)) return GASOLINA_COMUM
        if (cleaned.equals("Diesel", ignoreCase = true)) return DIESEL_S10
        return GASOLINA_COMUM
    }
}

data class FuelConsumptionCycle(
    val cycleNumber: Int,
    val startEntry: FuelEntryEntity,
    val endEntry: FuelEntryEntity,
    val partialEntries: List<FuelEntryEntity>,
    val distanceKm: Double,
    val totalLiters: Double,
    val kmPerLiter: Double,
    val totalCost: Double,
    val costPerKm: Double
)

data class ActiveFuelCycleProgress(
    val referenceFullTank: FuelEntryEntity,
    val partialEntries: List<FuelEntryEntity>,
    val accumulatedPartialLiters: Double,
    val accumulatedPartialCost: Double
)

data class AutomaticMeasurementStatus(
    val isActive: Boolean = false,
    val statusBadgeText: String = "AGUARDANDO PRIMEIRO TANQUE CHEIO",
    val referenceStartDateMs: Long? = null,
    val referenceStartOdometer: Double? = null,
    val currentCalculableDistanceKm: Double = 0.0,
    val partialFillsCount: Int = 0,
    val accumulatedPartialLiters: Double = 0.0,
    val accumulatedPartialCost: Double = 0.0,
    val preReferenceEntriesCount: Int = 0,
    val activeFuelType: String? = null,
    val guidanceMessage: String = WAITING_FULL_TANK_MESSAGE
) {
    companion object {
        const val STATUS_ACTIVE = "MEDIÇÃO EM ANDAMENTO"
        const val STATUS_WAITING = "AGUARDANDO PRIMEIRO TANQUE CHEIO"
        const val ACTIVE_GUIDANCE_MESSAGE =
            "Continue registrando seus abastecimentos normalmente. Ao completar o tanque novamente, o AUTOVEX calculará automaticamente o consumo do período."
        const val WAITING_FULL_TANK_MESSAGE =
            "Registre um abastecimento marcando Tanque Cheio para definir a referência inicial e iniciar a medição automática de consumo."
    }
}

data class FuelCyclesAnalysis(
    val completedCycles: List<FuelConsumptionCycle> = emptyList(),
    val activeCycle: ActiveFuelCycleProgress? = null,
    val cycleKmLByEntryId: Map<Long, Double?> = emptyMap(),
    val overallRealKmL: Double? = null,
    val overallCycleCostPerKm: Double? = null,
    val preReferenceEntriesCount: Int = 0
)

/**
 * Utilitários de Cálculo para o Módulo de Combustível do AUTOVEX 2.0.
 * Metodologia de Consumo Real Automático (km/L):
 * 1. O primeiro abastecimento marcado como tanque cheio define a referência inicial do ciclo.
 * 2. Abastecimentos parciais posteriores são acumulados e nunca encerram o ciclo.
 * 3. Somente um abastecimento marcado como Tanque Cheio encerra o ciclo anterior (se odômetro > referência).
 * 4. Ao fechar o ciclo, calcula distância, litros acumulados, média km/L, custo total e custo/km,
 *    iniciando automaticamente o ciclo seguinte com os dados desse tanque cheio.
 */
object FuelCalculationUtils {

    const val TANK_CAPACITY_EXCEEDED_ERROR =
        "A quantidade informada ultrapassa a capacidade do tanque configurada para o veículo. Verifique os litros ou a capacidade cadastrada."

    const val TANK_CAPACITY_MISSING_ERROR =
        "Capacidade do tanque não configurada ou inválida. Configure a capacidade no perfil do veículo antes de registrar abastecimentos."

    private const val LITER_TOLERANCE = 1e-6

    fun roundDecimal(value: Double, decimals: Int = 2): Double {
        if (!value.isFinite()) return 0.0
        return BigDecimal.valueOf(value)
            .setScale(decimals, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun analyzeConsumptionCycles(entries: List<FuelEntryEntity>): FuelCyclesAnalysis {
        val activeEntries = entries.filter { entry ->
            entry.deletedAt == null &&
                entry.odometer.isFinite() && entry.odometer >= 0.0 &&
                entry.liters.isFinite() && entry.liters > 0.0 &&
                entry.totalPrice.isFinite() && entry.totalPrice >= 0.0
        }
        if (activeEntries.isEmpty()) return FuelCyclesAnalysis()

        val sortedEntries = activeEntries.sortedWith(
            compareBy<FuelEntryEntity>({ it.odometer }, { it.timestamp }, { it.id })
        )

        val cycleKmLMap = mutableMapOf<Long, Double?>()
        val completedCycles = mutableListOf<FuelConsumptionCycle>()

        var referenceFullTank: FuelEntryEntity? = null
        var accumulatedPartials = mutableListOf<FuelEntryEntity>()
        var totalDistanceSum = 0.0
        var totalLitersSum = 0.0
        var totalCycleCostSum = 0.0
        var aggregateTotalsFinite = true
        var preReferenceCount = 0

        for (entry in sortedEntries) {
            if (!entry.isFullTank) {
                if (referenceFullTank != null) {
                    accumulatedPartials.add(entry)
                } else {
                    preReferenceCount++
                }
                cycleKmLMap[entry.id] = null
            } else {
                val prevRef = referenceFullTank
                if (prevRef != null) {
                    val distance = entry.odometer - prevRef.odometer
                    val partialLiters = accumulatedPartials.sumOf { it.liters }
                    val partialCost = accumulatedPartials.sumOf { it.totalPrice }
                    val totalLiters = entry.liters + partialLiters
                    val totalCost = entry.totalPrice + partialCost

                    val validCycleInputs = distance.isFinite() && distance > 0.0 &&
                        partialLiters.isFinite() && partialCost.isFinite() &&
                        totalLiters.isFinite() && totalLiters > 0.0 &&
                        totalCost.isFinite() && totalCost >= 0.0
                    if (validCycleInputs) {
                        val kmL = distance / totalLiters
                        val costKm = totalCost / distance
                        if (kmL.isFinite() && kmL > 0.0 && costKm.isFinite()) {
                            cycleKmLMap[entry.id] = kmL
                            completedCycles.add(
                                FuelConsumptionCycle(
                                    cycleNumber = completedCycles.size + 1,
                                    startEntry = prevRef,
                                    endEntry = entry,
                                    partialEntries = accumulatedPartials.toList(),
                                    distanceKm = distance,
                                    totalLiters = totalLiters,
                                    kmPerLiter = kmL,
                                    totalCost = totalCost,
                                    costPerKm = costKm
                                )
                            )
                            val nextDistance = totalDistanceSum + distance
                            val nextLiters = totalLitersSum + totalLiters
                            val nextCost = totalCycleCostSum + totalCost
                            if (nextDistance.isFinite() && nextLiters.isFinite() && nextCost.isFinite()) {
                                totalDistanceSum = nextDistance
                                totalLitersSum = nextLiters
                                totalCycleCostSum = nextCost
                            } else {
                                aggregateTotalsFinite = false
                            }
                        } else {
                            cycleKmLMap[entry.id] = null
                        }
                    } else {
                        cycleKmLMap[entry.id] = null
                    }
                } else {
                    cycleKmLMap[entry.id] = null
                }

                // Inicia automaticamente a próxima referência com o tanque cheio recém-registrado
                referenceFullTank = entry
                accumulatedPartials = mutableListOf()
            }
        }

        val activeCycle = referenceFullTank?.let { ref ->
            ActiveFuelCycleProgress(
                referenceFullTank = ref,
                partialEntries = accumulatedPartials.toList(),
                accumulatedPartialLiters = accumulatedPartials.sumOf { it.liters },
                accumulatedPartialCost = accumulatedPartials.sumOf { it.totalPrice }
            )
        }

        val overallRealKmL = if (aggregateTotalsFinite && completedCycles.isNotEmpty() && totalLitersSum > 0.0) {
            totalDistanceSum / totalLitersSum
        } else {
            null
        }

        val overallCycleCostPerKm = if (aggregateTotalsFinite && completedCycles.isNotEmpty() && totalDistanceSum > 0.0 && totalCycleCostSum > 0.0) {
            totalCycleCostSum / totalDistanceSum
        } else {
            null
        }

        return FuelCyclesAnalysis(
            completedCycles = completedCycles,
            activeCycle = activeCycle,
            cycleKmLByEntryId = cycleKmLMap,
            overallRealKmL = overallRealKmL,
            overallCycleCostPerKm = overallCycleCostPerKm,
            preReferenceEntriesCount = preReferenceCount
        )
    }

    fun buildAutomaticMeasurementStatus(
        entries: List<FuelEntryEntity>,
        currentVehicleOdometer: Double = 0.0
    ): AutomaticMeasurementStatus {
        val activeEntries = entries.filter { it.deletedAt == null }
        val analysis = analyzeConsumptionCycles(activeEntries)
        val active = analysis.activeCycle
        return if (active != null) {
            val maxEntryOdometer = activeEntries
                .mapNotNull { it.odometer.takeIf { value -> value.isFinite() && value >= 0.0 } }
                .maxOrNull() ?: 0.0
            val safeCurrentOdometer = currentVehicleOdometer.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val latestKnownOdometer = maxOf(safeCurrentOdometer, maxEntryOdometer)
            val calculableDistance = (latestKnownOdometer - active.referenceFullTank.odometer).coerceAtLeast(0.0)

            val allActiveFuels = (listOf(active.referenceFullTank.fuelType) + active.partialEntries.map { it.fuelType })
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase(Locale.ROOT) }
            val resolvedFuel = when {
                allActiveFuels.isEmpty() -> null
                allActiveFuels.size == 1 -> allActiveFuels.first()
                else -> "Misto (${allActiveFuels.joinToString(" + ")})"
            }

            AutomaticMeasurementStatus(
                isActive = true,
                statusBadgeText = AutomaticMeasurementStatus.STATUS_ACTIVE,
                referenceStartDateMs = active.referenceFullTank.timestamp,
                referenceStartOdometer = active.referenceFullTank.odometer,
                currentCalculableDistanceKm = calculableDistance,
                partialFillsCount = active.partialEntries.size,
                accumulatedPartialLiters = active.accumulatedPartialLiters,
                accumulatedPartialCost = active.accumulatedPartialCost,
                preReferenceEntriesCount = analysis.preReferenceEntriesCount,
                activeFuelType = resolvedFuel,
                guidanceMessage = AutomaticMeasurementStatus.ACTIVE_GUIDANCE_MESSAGE
            )
        } else {
            AutomaticMeasurementStatus(
                isActive = false,
                statusBadgeText = AutomaticMeasurementStatus.STATUS_WAITING,
                referenceStartDateMs = null,
                referenceStartOdometer = null,
                currentCalculableDistanceKm = 0.0,
                partialFillsCount = 0,
                accumulatedPartialLiters = 0.0,
                accumulatedPartialCost = 0.0,
                preReferenceEntriesCount = analysis.preReferenceEntriesCount,
                activeFuelType = null,
                guidanceMessage = AutomaticMeasurementStatus.WAITING_FULL_TANK_MESSAGE
            )
        }
    }

    fun calculateCycleKmLMap(entries: List<FuelEntryEntity>): Map<Long, Double?> {
        return analyzeConsumptionCycles(entries).cycleKmLByEntryId
    }

    fun calculateOverallRealKmL(entries: List<FuelEntryEntity>): Double? {
        return analyzeConsumptionCycles(entries).overallRealKmL
    }

    fun calculateCostPerKm(totalSpent: Double, totalDistanceKm: Double): Double? {
        return if (totalSpent.isFinite() && totalDistanceKm.isFinite() &&
            totalSpent > 0.0 && totalDistanceKm > 0.0) {
            totalSpent / totalDistanceKm
        } else {
            null
        }
    }

    fun calculateAveragePricePerLiter(entries: List<FuelEntryEntity>): Double? {
        val activeEntries = entries.mapNotNull { entry ->
            if (entry.deletedAt != null || !entry.liters.isFinite() || entry.liters <= 0.0) {
                return@mapNotNull null
            }
            val unitPrice = entry.pricePerLiter.takeIf { it.isFinite() && it > 0.0 }
                ?: entry.totalPrice.takeIf { it.isFinite() && it > 0.0 }
                    ?.div(entry.liters)
                ?: return@mapNotNull null
            val effectiveTotal = entry.totalPrice.takeIf { it.isFinite() && it > 0.0 }
                ?: (entry.liters * unitPrice)
            if (!effectiveTotal.isFinite() || effectiveTotal <= 0.0) null
            else entry.liters to effectiveTotal
        }
        if (activeEntries.isEmpty()) return null
        val totalSpent = activeEntries.sumOf { it.second }
        val totalLiters = activeEntries.sumOf { it.first }
        return if (totalSpent.isFinite() && totalLiters.isFinite() && totalLiters > 0.0) {
            (totalSpent / totalLiters).takeIf { it.isFinite() }
        } else null
    }

    fun filterByPeriod(
        entries: List<FuelEntryEntity>,
        period: FuelPeriodFilter
    ): List<FuelEntryEntity> {
        if (period == FuelPeriodFilter.ALL) return entries.filter { it.deletedAt == null }

        val now = Calendar.getInstance()
        val currentYear = now.get(Calendar.YEAR)
        val currentMonth = now.get(Calendar.MONTH)

        val thresholdTimeMs = when (period) {
            FuelPeriodFilter.THIS_MONTH -> {
                val cal = Calendar.getInstance()
                cal.set(currentYear, currentMonth, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            FuelPeriodFilter.LAST_30_DAYS -> System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
            FuelPeriodFilter.LAST_90_DAYS -> System.currentTimeMillis() - (90L * 24 * 60 * 60 * 1000)
            FuelPeriodFilter.THIS_YEAR -> {
                val cal = Calendar.getInstance()
                cal.set(currentYear, 0, 1, 0, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis
            }
            FuelPeriodFilter.ALL -> 0L
        }

        return entries.filter { it.deletedAt == null && it.timestamp >= thresholdTimeMs }
    }

    fun filterByFuelType(
        entries: List<FuelEntryEntity>,
        fuelType: String
    ): List<FuelEntryEntity> {
        val activeEntries = entries.filter { it.deletedAt == null }
        if (fuelType.equals("TODOS", ignoreCase = true) || fuelType.isBlank()) {
            return activeEntries
        }
        if (fuelType.equals(FuelTypeCatalog.OUTROS, ignoreCase = true)) {
            return activeEntries.filter { !FuelTypeCatalog.isStandardPreset(it.fuelType) }
        }
        return activeEntries.filter { it.fuelType.equals(fuelType, ignoreCase = true) }
    }

    fun validateTankCapacityForSingleFill(
        liters: Double?,
        tankCapacityLiters: Double?
    ): ValidationResult {
        if (tankCapacityLiters == null || !tankCapacityLiters.isFinite() || tankCapacityLiters <= 0.0) {
            return ValidationResult.Error(TANK_CAPACITY_MISSING_ERROR)
        }
        if (liters == null || !liters.isFinite() || liters <= 0.0) {
            return ValidationResult.Error("Quantidade de litros deve ser maior que zero.")
        }
        if (liters > tankCapacityLiters + LITER_TOLERANCE) {
            return ValidationResult.Error(TANK_CAPACITY_EXCEEDED_ERROR)
        }
        return ValidationResult.Success
    }

    fun validateFuelEntry(
        odometer: Double?,
        liters: Double?,
        pricePerLiter: Double?,
        totalPrice: Double?,
        fuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
        lastKnownOdometer: Double = 0.0,
        isEditMode: Boolean = false,
        tankCapacityLiters: Double? = null
    ): ValidationResult {
        val cleanedFuel = fuelType.trim()
        if (cleanedFuel.isEmpty() || cleanedFuel.equals("1.0 Flex", ignoreCase = true)) {
            return ValidationResult.Error("Selecione um tipo de combustível válido.")
        }
        if (odometer == null || !odometer.isFinite() || odometer < 0) {
            return ValidationResult.Error("Quilometragem inválida.")
        }
        if (!isEditMode && lastKnownOdometer > 0 && odometer < lastKnownOdometer) {
            return ValidationResult.Error(
                "Quilometragem (%.0f km) não pode ser inferior à leitura atual do veículo (%.0f km)."
                    .format(odometer, lastKnownOdometer)
            )
        }
        if (liters == null || !liters.isFinite() || liters <= 0) {
            return ValidationResult.Error("Quantidade de litros deve ser maior que zero.")
        }
        if (tankCapacityLiters != null) {
            val capacityCheck = validateTankCapacityForSingleFill(liters, tankCapacityLiters)
            if (capacityCheck is ValidationResult.Error) {
                return capacityCheck
            }
        }
        if (pricePerLiter == null || !pricePerLiter.isFinite() || pricePerLiter <= 0) {
            return ValidationResult.Error("Preço por litro deve ser maior que zero.")
        }
        if (totalPrice == null || !totalPrice.isFinite() || totalPrice <= 0) {
            return ValidationResult.Error("Valor total deve ser maior que zero.")
        }

        return ValidationResult.Success
    }

    sealed class ValidationResult {
        object Success : ValidationResult()
        data class Error(val message: String) : ValidationResult()
    }
}

enum class FuelPeriodFilter(val label: String) {
    ALL("Todos"),
    THIS_MONTH("Este Mês"),
    LAST_30_DAYS("30 Dias"),
    LAST_90_DAYS("90 Dias"),
    THIS_YEAR("Este Ano")
}
