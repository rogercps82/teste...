package com.example.features.trips

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import java.text.Normalizer
import java.util.Locale

/** Custos estimados sem inventar preço ou consumo quando os dados não estão disponíveis. */
data class TripCostBreakdown(
    val fuelLiters: Double,
    val fuelPricePerLiter: Double?,
    val fuelCost: Double?,
    val tollCost: Double,
    val idleTimeMs: Long?,
    val idleFuelLiters: Double?,
    val idleFuelCost: Double?,
    val totalCost: Double?,
    val costPerKm: Double?,
    val similarTripsCount: Int,
    val averageSimilarCostPerKm: Double?,
    val savingsVsSimilarRoutes: Double?,
    val oppositePurposeTripsCount: Int,
    val averageOppositePurposeCostPerKm: Double?,
    val differenceVsOtherPurposePerKm: Double?,
    val isFuelCostComplete: Boolean
)

object TripCostAnalyticsEngine {
    fun calculate(
        trip: TripEntryEntity,
        distanceKm: Double,
        fuelType: String?,
        estimatedFuelLiters: Double?,
        idleFuelLiters: Double?,
        idleTimeMs: Long?,
        fuelEntries: List<FuelEntryEntity>,
        tollEntries: List<TollEntryEntity>,
        historicalTrips: List<TripEntryEntity>
    ): TripCostBreakdown {
        val distance = distanceKm.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val validEstimatedLiters = estimatedFuelLiters?.takeIf { it.isFinite() && it >= 0.0 }
        val liters = validEstimatedLiters ?: 0.0
        val idleLiters = idleFuelLiters?.takeIf { it.isFinite() && it >= 0.0 }
        val price = resolveFuelPrice(fuelEntries, fuelType, trip.endTimestamp ?: trip.startTimestamp)
        val fuelCost = if (validEstimatedLiters != null) {
            price?.let { liters * it }?.takeIf { it.isFinite() && it >= 0.0 }
        } else null
        val idleCost = if (price != null && idleLiters != null) {
            (idleLiters * price).takeIf { it.isFinite() && it >= 0.0 }
        } else null
        val tollCost = tollEntries.asSequence()
            .filter { it.deletedAt == null && it.tripId == trip.id && it.amount.isFinite() && it.amount >= 0.0 }
            .fold(0.0) { total, toll ->
                val next = total + toll.amount
                if (next.isFinite()) next else Double.MAX_VALUE
            }
        val hasEstimate = validEstimatedLiters != null
        val complete = hasEstimate && price != null && fuelCost != null
        val rawTotal = if (complete) fuelCost + tollCost else null
        val total = rawTotal?.takeIf { it.isFinite() && it >= 0.0 }
        val perKm = total?.takeIf { distance > 0.0 }?.div(distance)?.takeIf { it.isFinite() && it >= 0.0 }

        val comparable = historicalTrips.asSequence()
            .filter { it.id != trip.id && it.deletedAt == null && it.endTimestamp != null && it.endOdometer != null }
            .filter {
                normalizeRoute(it.origin) == normalizeRoute(trip.origin) &&
                    normalizeRoute(it.destination) == normalizeRoute(trip.destination)
            }
            .filter { it.purpose.equals(trip.purpose, ignoreCase = true) }
            .mapNotNull { old ->
                val oldDistance = ((old.endOdometer ?: old.startOdometer) - old.startOdometer)
                    .takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
                val oldLiters = old.estimatedTotalFuelLiters
                    ?: old.estimatedDrivingFuelLiters?.let { it + (old.estimatedIdleFuelLiters ?: 0.0) }
                    ?: return@mapNotNull null
                val oldPrice = resolveFuelPrice(
                    fuelEntries, old.fuelTypeAtStart, old.endTimestamp ?: old.startTimestamp
                ) ?: return@mapNotNull null
                val oldTolls = tollEntries.asSequence()
                    .filter { it.deletedAt == null && it.tripId == old.id && it.amount.isFinite() && it.amount >= 0.0 }
                    .sumOf { it.amount }
                (oldLiters * oldPrice + oldTolls) / oldDistance
            }
            .filter { it.isFinite() && it >= 0.0 }
            .toList()
        val similarAverage = comparable.takeIf { it.isNotEmpty() }?.average()
        val savings = if (perKm != null && similarAverage != null) {
            ((similarAverage - perKm) * distance).takeIf { it.isFinite() }
        } else null
        val oppositePurposeCosts = historicalTrips.asSequence()
            .filter { it.id != trip.id && it.deletedAt == null && it.endTimestamp != null && it.endOdometer != null }
            .filter {
                normalizeRoute(it.origin) == normalizeRoute(trip.origin) &&
                    normalizeRoute(it.destination) == normalizeRoute(trip.destination)
            }
            .filter { !it.purpose.equals(trip.purpose, ignoreCase = true) }
            .mapNotNull { old ->
                val oldDistance = ((old.endOdometer ?: old.startOdometer) - old.startOdometer)
                    .takeIf { it.isFinite() && it > 0.0 } ?: return@mapNotNull null
                val oldLiters = old.estimatedTotalFuelLiters
                    ?: old.estimatedDrivingFuelLiters?.let { it + (old.estimatedIdleFuelLiters ?: 0.0) }
                    ?: return@mapNotNull null
                val oldPrice = resolveFuelPrice(
                    fuelEntries, old.fuelTypeAtStart, old.endTimestamp ?: old.startTimestamp
                ) ?: return@mapNotNull null
                val oldTolls = tollEntries.asSequence()
                    .filter { it.deletedAt == null && it.tripId == old.id && it.amount.isFinite() && it.amount >= 0.0 }
                    .sumOf { it.amount }
                (oldLiters * oldPrice + oldTolls) / oldDistance
            }
            .filter { it.isFinite() && it >= 0.0 }
            .toList()
        val oppositeAverage = oppositePurposeCosts.takeIf { it.isNotEmpty() }?.average()

        return TripCostBreakdown(
            fuelLiters = liters,
            fuelPricePerLiter = price,
            fuelCost = fuelCost,
            tollCost = tollCost,
            idleTimeMs = idleTimeMs?.takeIf { it >= 0L },
            idleFuelLiters = idleLiters,
            idleFuelCost = idleCost,
            totalCost = total,
            costPerKm = perKm,
            similarTripsCount = comparable.size,
            averageSimilarCostPerKm = similarAverage,
            savingsVsSimilarRoutes = savings,
            oppositePurposeTripsCount = oppositePurposeCosts.size,
            averageOppositePurposeCostPerKm = oppositeAverage,
            differenceVsOtherPurposePerKm = if (perKm != null && oppositeAverage != null) perKm - oppositeAverage else null,
            isFuelCostComplete = complete
        )
    }

    private fun resolveFuelPrice(entries: List<FuelEntryEntity>, fuelType: String?, atOrBefore: Long): Double? {
        val target = normalizeFuel(fuelType)
        return entries.asSequence()
            .filter { it.deletedAt == null && it.timestamp <= atOrBefore }
            .filter { it.pricePerLiter.isFinite() && it.pricePerLiter > 0.0 }
            .filter { target.isBlank() || normalizeFuel(it.fuelType) == target }
            .maxByOrNull { it.timestamp }
            ?.pricePerLiter
    }

    private fun normalizeFuel(value: String?): String = value.orEmpty().trim().lowercase(Locale.ROOT)

    private fun normalizeRoute(value: String): String =
        Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .lowercase(Locale.ROOT)
            .replace("[^a-z0-9]+".toRegex(), " ")
            .trim()
}
